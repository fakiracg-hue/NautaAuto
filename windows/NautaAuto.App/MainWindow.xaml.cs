using System;
using System.ComponentModel;
using System.Net;
using System.Net.Http;
using System.Net.NetworkInformation;
using System.Net.Security;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Text.RegularExpressions;
using System.Threading;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Threading;
using Microsoft.Win32;
using NautaAuto.Core;
using Forms = System.Windows.Forms;

namespace NautaAuto.App;

public partial class MainWindow : Window
{
    private const string RunKey = @"Software\Microsoft\Windows\CurrentVersion\Run";
    private readonly Settings _settings = Settings.Load();
    private readonly NautaClient _client;
    private readonly Forms.NotifyIcon _tray;
    private readonly Announcer _announcer = new();
    private readonly Voice _voice = new();
    private readonly CancellationTokenSource _cts = new();
    private readonly SemaphoreSlim _wake = new(0, 1);
    private DateTime _pausedUntil = DateTime.MinValue;
    private bool _blocked;
    private bool _exiting;
    private string _lastKey = "";

    // Contador local del tiempo restante: se resincroniza con el portal, pero avanza cada segundo
    private long? _baseSeconds;
    private long _baseAt;
    private bool _connected;
    private readonly DispatcherTimer _clock = new() { Interval = TimeSpan.FromSeconds(1) };

    public MainWindow()
    {
        InitializeComponent();
        Loaded += (_, _) => Fx.StaggerIn(Root);
        _client = new NautaClient(CreateHandler) { Session = _settings.Session };
        UserBox.Text = _settings.User;
        VoiceBox.IsChecked = _settings.Voice;
        UpdateCertText();

        // La reconexión automática es permanente: también arranca con Windows (una vez)
        if (!_settings.StartupConfigured)
        {
            SetStartup(true);
            _settings.StartupConfigured = true;
            _settings.Save();
        }
        using (var key = Registry.CurrentUser.OpenSubKey(RunKey))
            StartupBox.IsChecked = key?.GetValue("NautaAuto") != null;

        _tray = new Forms.NotifyIcon
        {
            Icon = System.Drawing.Icon.ExtractAssociatedIcon(Environment.ProcessPath!),
            Text = "NautaAuto",
            Visible = true,
            ContextMenuStrip = new Forms.ContextMenuStrip(),
        };
        _tray.ContextMenuStrip.Items.Add("Abrir", null, (_, _) => Restore());
        _tray.ContextMenuStrip.Items.Add("Salir", null, (_, _) => { _exiting = true; Close(); });
        _tray.DoubleClick += (_, _) => Restore();

        _clock.Tick += (_, _) => RenderTime();
        _clock.Start();
        // Al cambiar la red se reintenta de inmediato
        NetworkChange.NetworkAddressChanged += (_, _) => Dispatcher.BeginInvoke(() => Kick(false));
        RunLoop();
    }

    private void Restore() { Show(); WindowState = WindowState.Normal; Activate(); }

    /// <summary>La reconexión es permanente: cerrar la ventana la deja junto al reloj.</summary>
    protected override void OnClosing(CancelEventArgs e)
    {
        if (!_exiting) { e.Cancel = true; Hide(); return; }
        _cts.Cancel();
        _clock.Stop();
        _voice.Dispose();
        _tray.Dispose();
        base.OnClosing(e);
    }

    private HttpMessageHandler CreateHandler(CookieContainer cookies) => new SocketsHttpHandler
    {
        CookieContainer = cookies,
        AllowAutoRedirect = false,
        UseProxy = false,
        ConnectTimeout = TimeSpan.FromSeconds(10),
        SslOptions = new SslClientAuthenticationOptions { RemoteCertificateValidationCallback = ValidateCertificate },
    };

    /// <summary>
    /// Certificado del sistema o el del portal, obtenido y renovado automáticamente.
    /// El certificado solo se acepta para secure.etecsa.net; aún no se ha enviado ningún dato.
    /// </summary>
    private bool ValidateCertificate(object sender, X509Certificate? cert, X509Chain? chain, SslPolicyErrors errors)
    {
        if (cert == null) return false;
        if (errors == SslPolicyErrors.None) return true;
        if (sender is not SslStream { TargetHostName: "secure.etecsa.net" }) return false;
        var print = Convert.ToHexString(SHA256.HashData(cert.GetRawCertData()));
        if (_settings.CertPin != print)
        {
            var renewed = _settings.CertPin != null;
            _settings.CertPin = print;
            _settings.Save();
            Dispatcher.BeginInvoke(() =>
            {
                UpdateCertText();
                if (renewed) _tray.ShowBalloonTip(4000, "NautaAuto", "Certificado del portal actualizado automáticamente", Forms.ToolTipIcon.Info);
            });
        }
        return true;
    }

    private void UpdateCertText() =>
        CertText.Text = "Certificado del portal: " +
            (_settings.CertPin is { } p ? $"obtenido automáticamente ({p[..16]}…)" : "se obtiene solo al ver el portal");

    // ---- estado y tiempo restante ----

    private long? CurrentSeconds() =>
        _baseSeconds is { } b ? Math.Max(0, b - (Environment.TickCount64 - _baseAt) / 1000) : null;

    private void SyncTime(string? text, bool force)
    {
        if (TimeFormat.Parse(text) is not { } fromPortal) return;
        var local = CurrentSeconds();
        // Solo se corrige si hay una diferencia apreciable, para que no salte de un lado a otro
        if (force || local == null || Math.Abs(local.Value - fromPortal) > 90)
        {
            _baseSeconds = fromPortal;
            _baseAt = Environment.TickCount64;
        }
        RenderTime();
    }

    private void RenderTime() =>
        TimeText.Text = _connected && CurrentSeconds() is { } s ? TimeFormat.Format(s) : "—";

    private void SetStatus(string status, string color, string detail, string? time = null)
    {
        _connected = status == "Conectado";
        StatusText.Text = "● " + status;
        var brush = (SolidColorBrush)new BrushConverter().ConvertFromString(color)!;
        StatusText.Foreground = brush;
        StatusText.BeginAnimation(OpacityProperty, new DoubleAnimation(0.2, 1, TimeSpan.FromMilliseconds(350)));
        RingArc.Stroke = brush;
        if (status == "Conectando")
        {
            // arco de 270° que gira mientras conecta (130 px de diámetro útil / 10 px de grosor)
            RingArc.StrokeDashArray = new DoubleCollection { 30.6, 10.2 };
            RingSpin.BeginAnimation(RotateTransform.AngleProperty,
                new DoubleAnimation(0, 360, TimeSpan.FromSeconds(1.3)) { RepeatBehavior = RepeatBehavior.Forever });
        }
        else
        {
            RingSpin.BeginAnimation(RotateTransform.AngleProperty, null);
            RingSpin.Angle = 0;
            RingArc.StrokeDashArray = new DoubleCollection();
        }
        DetailText.Text = detail;
        Busy.Visibility = status == "Conectando" ? Visibility.Visible : Visibility.Collapsed;
        if (time != null) SyncTime(time, force: detail.StartsWith("Sesión iniciada"));
        RenderTime();
        _tray.Text = "NautaAuto: " + status;

        var key = status + detail;
        if (key == _lastKey) return; // sin repetir en el registro
        _lastKey = key;
        LogList.Items.Insert(0, $"{DateTime.Now:HH:mm:ss}  {status}: {detail}");
        while (LogList.Items.Count > 100) LogList.Items.RemoveAt(100);

        var state = status switch
        {
            "Conectado" => Conn.Connected,
            "Conectando" => Conn.Connecting,
            "Error" => Conn.Error,
            _ => Conn.Disconnected,
        };
        if (_announcer.Next(state) is { } phrase && _settings.Voice)
        {
            _tray.ShowBalloonTip(4000, "NautaAuto", phrase, Forms.ToolTipIcon.Info);
            _voice.Say(phrase);
        }
    }

    private void SaveSession() { _settings.Session = _client.Session; _settings.Save(); }

    /// <summary>Un ciclo de comprobación y login. Devuelve (conectado, se puede reintentar).</summary>
    private async Task<(bool, bool)> AttemptAsync()
    {
        switch (await _client.CheckAsync())
        {
            case Status.Online:
                SetStatus("Conectado", "#3DDC97", "Hay Internet", await _client.TimeLeftAsync());
                return (true, true);
            case Status.Unreachable:
                SetStatus("Error", "#FF5370", "Sin red o el portal no responde");
                return (false, true);
        }
        SetStatus("Conectando", "#22E5FF", "Iniciando sesión…");
        var result = await _client.LoginAsync(_settings.User, _settings.Password);
        SaveSession();
        if (result.Ok) SetStatus("Conectado", "#3DDC97", result.Message, result.TimeLeft);
        else SetStatus("Error", "#FF5370", result.Message);
        return (result.Ok, result.Retryable);
    }

    // ---- bucle permanente ----

    /// <summary>Espera, pero se despierta antes si cambia la red o el usuario pide reintentar.</summary>
    private Task Sleep(TimeSpan time) => _wake.WaitAsync(time, _cts.Token);

    private void Kick(bool clearBlock)
    {
        if (clearBlock) { _blocked = false; _pausedUntil = DateTime.MinValue; }
        try { _wake.Release(); } catch (SemaphoreFullException) { }
    }

    private async void RunLoop()
    {
        var failures = 0;
        while (!_cts.IsCancellationRequested)
        {
            try
            {
                if (_settings.Password == "")
                {
                    SetStatus("Desconectado", "#FFB74D", "Guarde sus credenciales");
                    await Sleep(TimeSpan.FromSeconds(30));
                    continue;
                }
                if (_settings.ManualOff)
                {
                    SetStatus("Desconectado", "#FFB74D", "Desconectado. Pulse «Conectar ahora» para volver a conectar");
                    await Sleep(TimeSpan.FromSeconds(30));
                    continue;
                }
                if (_blocked)
                {
                    SetStatus("Desconectado", "#FFB74D", "Detenido: revise usuario y contraseña y pulse Conectar ahora");
                    await Sleep(TimeSpan.FromSeconds(30));
                    continue;
                }
                var paused = _pausedUntil - DateTime.UtcNow;
                if (paused > TimeSpan.Zero)
                {
                    SetStatus("Desconectado", "#FFB74D", "Reconexión en pausa");
                    await Sleep(paused < TimeSpan.FromSeconds(30) ? paused : TimeSpan.FromSeconds(30));
                    continue;
                }
                var (connected, retry) = await AttemptAsync();
                // Insistir con datos erróneos (clave, saldo, bloqueo) puede bloquear la cuenta
                if (!retry) _blocked = true;
                failures = connected ? 0 : failures + 1;
                await Sleep(Portal.RetryDelay(failures));
            }
            catch (OperationCanceledException) { break; }
            catch (Exception e)
            {
                SetStatus("Error", "#FF5370", "Fallo inesperado: " + e.GetType().Name);
                failures++;
                try { await Sleep(Portal.RetryDelay(failures)); } catch (OperationCanceledException) { break; }
            }
        }
    }

    // ---- botones ----

    private void Connect_Click(object sender, RoutedEventArgs e)
    {
        _settings.ManualOff = false; // vuelve a funcionar la reconexión automática
        _settings.Save();
        Kick(true);
    }

    private async void Disconnect_Click(object sender, RoutedEventArgs e)
    {
        _settings.ManualOff = true;
        _settings.Save();
        var ok = await _client.LogoutAsync();
        SaveSession();
        _baseSeconds = null;
        if (ok) SetStatus("Desconectado", "#FFB74D", "Sesión cerrada. Pulse «Conectar ahora» para volver a conectar");
        else SetStatus("Error", "#FF5370", "No se pudo cerrar la sesión; use el portal en el navegador");
    }

    private static void SetStartup(bool on)
    {
        using var key = Registry.CurrentUser.CreateSubKey(RunKey);
        if (on) key.SetValue("NautaAuto", $"\"{Environment.ProcessPath}\"");
        else key.DeleteValue("NautaAuto", false);
    }

    private void Startup_Click(object sender, RoutedEventArgs e) => SetStartup(StartupBox.IsChecked == true);

    private void Voice_Click(object sender, RoutedEventArgs e)
    {
        _settings.Voice = VoiceBox.IsChecked == true;
        _settings.Save();
    }

    private void Save_Click(object sender, RoutedEventArgs e)
    {
        var user = UserBox.Text.Trim().ToLowerInvariant();
        var password = PasswordBox.Password != "" ? PasswordBox.Password : user == _settings.User ? _settings.Password : "";
        if (!Regex.IsMatch(user, @"^[^@\s]+@nauta\.(com|co)\.cu$") || password == "")
        {
            SetStatus("Error", "#FF5370", "Revise el usuario y la contraseña");
            return;
        }
        _settings.User = user;
        _settings.Password = password;
        _settings.Save();
        PasswordBox.Clear();
        SetStatus("Desconectado", "#FFB74D", "Credenciales guardadas cifradas");
        Kick(true); // reintenta ya, también si estaba detenido por datos erróneos
    }

    private void Forget_Click(object sender, RoutedEventArgs e)
    {
        _settings.User = _settings.Password = "";
        _settings.Save();
        UserBox.Clear();
        PasswordBox.Clear();
        _baseSeconds = null;
        SetStatus("Desconectado", "#FFB74D", "Credenciales borradas");
    }
}
