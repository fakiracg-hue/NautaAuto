using System;
using System.Collections.Generic;
using System.Linq;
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
using System.Windows.Controls;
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

    // Varias cuentas y aviso de poco tiempo
    private readonly HashSet<string> _failedAccounts = new();
    private readonly LowTime _lowTime = new();
    private long? _lastLeft;
    private bool _exhaustedSpoken;
    private bool _skipSleep;
    private DateTime? _connectedAt;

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
        RefreshAccounts();
        RefreshWarn();
        VersionText.Text = $"v{AppInfo.Version} (compilación {AppInfo.Build})";
        AboutVersion.Text = AppInfo.Text;
        BuildChangelog();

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
        // Acceso rápido: conectar y desconectar sin abrir la ventana
        _tray.ContextMenuStrip.Items.Add("Conectar ahora", null, (_, _) => ConnectNow());
        _tray.ContextMenuStrip.Items.Add("Desconectar", null, async (_, _) => await DisconnectAsync());
        _tray.ContextMenuStrip.Items.Add(new Forms.ToolStripSeparator());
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

    private void RenderTime()
    {
        // Nauta Plus: mismo contador del portal (HH:MM:SS) con un pequeño infinito animado
        var plus = UsernameFormat.IsPlus(_settings.User);
        PlusPanel.Visibility = plus ? Visibility.Visible : Visibility.Collapsed;
        InfinityGlint.Visibility = plus && _connected ? Visibility.Visible : Visibility.Collapsed;
        TimeCaption.Text = plus ? "Nauta Plus · tiempo restante" : "Tiempo restante";
        TimeText.Text = _connected && CurrentSeconds() is { } s ? TimeFormat.Format(s) : "—";
    }

    private static void Toggle(UIElement body, TextBlock arrow)
    {
        var open = body.Visibility != Visibility.Visible;
        body.Visibility = open ? Visibility.Visible : Visibility.Collapsed;
        arrow.Text = open ? "▴" : "▾";
    }

    private void LogHeader_Click(object sender, System.Windows.Input.MouseButtonEventArgs e) => Toggle(LogList, LogArrow);

    private void ChangelogHeader_Click(object sender, System.Windows.Input.MouseButtonEventArgs e) =>
        Toggle(ChangelogPanel, ChangelogArrow);

    private void BuildChangelog()
    {
        foreach (var release in Changelog.Releases)
        {
            ChangelogPanel.Children.Add(new TextBlock
            {
                Text = "Versión " + release.Version, FontWeight = FontWeights.SemiBold,
                Foreground = (System.Windows.Media.Brush)FindResource("Cyan"), Margin = new Thickness(0, 6, 0, 2),
            });
            foreach (var change in release.Changes)
                ChangelogPanel.Children.Add(new TextBlock
                {
                    Text = "•  " + change, TextWrapping = TextWrapping.Wrap, FontSize = 12,
                    Foreground = (System.Windows.Media.Brush)FindResource("TextDim"),
                });
        }
    }

    private void SetStatus(string status, string color, string detail, string? time = null)
    {
        _connected = status == "Conectado";
        // Anota cuánto duró cada conexión
        if (_connected) _connectedAt ??= DateTime.UtcNow;
        else if (_connectedAt is { } since)
        {
            _connectedAt = null;
            AddLog("Conexión activa durante " + TimeFormat.Format((long)(DateTime.UtcNow - since).TotalSeconds));
        }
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
        AddLog($"{status}: {detail}");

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

    private void AddLog(string text)
    {
        LogList.Items.Insert(0, $"{DateTime.Now:HH:mm:ss}  {text}");
        while (LogList.Items.Count > 100) LogList.Items.RemoveAt(100);
        LogTitle.Text = $"Registro de eventos ({LogList.Items.Count})";
    }

    /// <summary>Aviso con globo y voz (si las voces están activadas).</summary>
    private void Alert(string text)
    {
        _tray.ShowBalloonTip(4000, "NautaAuto", text, Forms.ToolTipIcon.Info);
        if (_settings.Voice) _voice.Say(text);
    }

    private void SaveSession() { _settings.Session = _client.Session; _settings.Save(); }

    /// <summary>Un ciclo de comprobación y login. Devuelve (conectado, se puede reintentar).</summary>
    private bool _genericFailure;

    private async Task<(bool, bool)> AttemptAsync()
    {
        _genericFailure = false;
        switch (await _client.CheckAsync())
        {
            case Status.Online:
                var left = await _client.TimeLeftAsync();
                SetStatus("Conectado", "#3DDC97", "Hay Internet", left);
                AfterConnected(left);
                return (true, true);
            case Status.Unreachable:
                SetStatus("Error", "#FF5370", "Sin red o el portal no responde");
                return (false, true);
        }
        SetStatus("Conectando", "#22E5FF", "Iniciando sesión…");
        var result = await _client.LoginAsync(_settings.User, _settings.Password);
        _genericFailure = !result.Ok && result.Generic;
        SaveSession();
        if (result.Ok)
        {
            SetStatus("Conectado", "#3DDC97", result.Message, result.TimeLeft);
            AfterConnected(result.TimeLeft);
        }
        else
        {
            _lastLeft = null;
            _lowTime.Reset();
            SetStatus("Error", "#FF5370", result.Message);
            if (!result.Retryable)
            {
                var exhausted = Exhausted.IsExhausted(result.Message);
                if (TrySwitchAccount(exhausted)) return (false, true);
                if (exhausted) Alert(Exhausted.Phrase(_settings.User, null));
            }
        }
        return (result.Ok, result.Retryable);
    }

    /// <summary>Con la conexión lograda: vuelve a armar el cambio de cuenta y avisa si queda poco tiempo.</summary>
    private void AfterConnected(string? time)
    {
        _failedAccounts.Clear();
        _lastLeft = TimeFormat.Parse(time);
        if (_lastLeft is <= 0)
        {
            // El contador llegó a cero con la cuenta en uso
            if (!_exhaustedSpoken)
            {
                _exhaustedSpoken = true;
                Alert($"La cuenta {_settings.User} se quedó sin tiempo.");
            }
        }
        else _exhaustedSpoken = false;
        if (_lowTime.Check(_lastLeft, _settings.WarnMinutes))
        {
            var m = (_lastLeft!.Value + 59) / 60;
            Alert($"Quedan {m} {(m == 1 ? "minuto" : "minutos")} de conexión");
        }
    }

    /// <summary>La cuenta en uso no sirve (sin tiempo, saldo o clave): pasa a la siguiente si hay otra.</summary>
    private bool TrySwitchAccount(bool exhausted)
    {
        _failedAccounts.Add(_settings.User);
        var names = _settings.Accounts.Select(a => a.User).ToList();
        if (AccountRotation.NextIndex(names, _settings.ActiveIndex, _failedAccounts) is not { } next) return false;
        var old = _settings.User;
        _settings.SetActive(next);
        _settings.Save();
        SetStatus("Conectando", "#22E5FF", "Cambiando a la cuenta " + _settings.User);
        Alert(exhausted ? Exhausted.Phrase(old, _settings.User) : $"Cuenta {old} sin servicio; cambiando a {_settings.User}");
        RefreshAccounts();
        _skipSleep = true;
        return true;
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
                if (_skipSleep) { _skipSleep = false; failures = 0; continue; } // se cambió de cuenta: probar ya
                // Insistir con datos erróneos (clave, saldo, bloqueo) puede bloquear la cuenta
                if (!retry) _blocked = true;
                failures = connected ? 0 : failures + 1;
                var wait = Portal.RetryDelay(failures);
                // Error genérico del portal: insistir cada pocos segundos acerca la cuenta al bloqueo
                // (código de verificación tras 5 fallos, bloqueo de 5 min tras 30). Se espacia hasta 5 min.
                if (_genericFailure) wait = TimeSpan.FromSeconds(Math.Max(wait.TotalSeconds, Math.Min(60 * failures, 300)));
                // Para no pasarse del umbral del aviso de poco tiempo
                if (connected && _lastLeft is { } left && _settings.WarnMinutes > 0 && left > _settings.WarnMinutes * 60L)
                {
                    var untilWarn = TimeSpan.FromSeconds(left - _settings.WarnMinutes * 60L + 1);
                    if (untilWarn < wait) wait = untilWarn;
                }
                await Sleep(wait < TimeSpan.FromSeconds(1) ? TimeSpan.FromSeconds(1) : wait);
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

    private void Connect_Click(object sender, RoutedEventArgs e) => ConnectNow();

    private void ConnectNow()
    {
        _settings.ManualOff = false; // vuelve a funcionar la reconexión automática
        _settings.Save();
        Kick(true);
    }

    private async void Disconnect_Click(object sender, RoutedEventArgs e) => await DisconnectAsync();

    private async Task DisconnectAsync()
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
        var password = PasswordBox.Password != ""
            ? PasswordBox.Password
            : _settings.Accounts.FirstOrDefault(a => a.User == user)?.Password ?? "";
        if (!UsernameFormat.IsValid(user) || password == "")
        {
            SetStatus("Error", "#FF5370", "Revise el usuario (@nauta.com.cu, @nauta.co.cu o @nautaplus) y la contraseña");
            return;
        }
        _settings.Upsert(user, password);
        _settings.Save();
        PasswordBox.Clear();
        RefreshAccounts();
        SetStatus("Desconectado", "#FFB74D", "Credenciales guardadas cifradas");
        Kick(true); // reintenta ya, también si estaba detenido por datos erróneos
    }

    private void Forget_Click(object sender, RoutedEventArgs e)
    {
        _settings.ClearAccounts();
        _settings.Save();
        UserBox.Clear();
        PasswordBox.Clear();
        _baseSeconds = null;
        RefreshAccounts();
        SetStatus("Desconectado", "#FFB74D", "Todas las cuentas borradas");
    }

    // ---- cuentas y aviso de poco tiempo ----

    private static Button SmallButton(string text, bool filled, double width) => new()
    {
        Content = text, Width = width, Height = 30, Margin = new Thickness(4, 0, 0, 0),
        Style = (Style)Application.Current.FindResource(filled ? "GradientButton" : "OutlineButton"),
    };

    /// <summary>Lista las cuentas guardadas, con botones Usar y Quitar.</summary>
    private void RefreshAccounts()
    {
        AccountsPanel.Children.Clear();
        AccountsTitle.Visibility = _settings.Accounts.Count > 0 ? Visibility.Visible : Visibility.Collapsed;
        foreach (var account in _settings.Accounts.ToList())
        {
            var active = account.User == _settings.User;
            var row = new DockPanel { Margin = new Thickness(0, 3, 0, 3) };
            var remove = SmallButton("Quitar", false, 60);
            remove.Foreground = new SolidColorBrush(Color.FromRgb(0xFF, 0x53, 0x70));
            remove.Click += (_, _) => RemoveAccount(account.User);
            DockPanel.SetDock(remove, Dock.Right);
            row.Children.Add(remove);
            if (active)
            {
                var tag = new TextBlock { Text = "En uso", Foreground = new SolidColorBrush(Color.FromRgb(0x3D, 0xDC, 0x97)), VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(6, 0, 4, 0) };
                DockPanel.SetDock(tag, Dock.Right);
                row.Children.Add(tag);
            }
            else
            {
                var use = SmallButton("Usar", true, 52);
                use.Click += async (_, _) => await UseAccount(account.User);
                DockPanel.SetDock(use, Dock.Right);
                row.Children.Add(use);
            }
            row.Children.Add(new TextBlock
            {
                Text = account.User, VerticalAlignment = VerticalAlignment.Center, TextTrimming = TextTrimming.CharacterEllipsis,
                Foreground = active ? (Brush)FindResource("Cyan") : (Brush)FindResource("TextMain"),
            });
            AccountsPanel.Children.Add(row);
        }
    }

    /// <summary>Cambia a otra cuenta: cierra la sesión actual y conecta con la elegida.</summary>
    private async Task UseAccount(string user)
    {
        var index = _settings.Accounts.FindIndex(a => a.User == user);
        if (index < 0 || user == _settings.User) return;
        _settings.SetActive(index);
        _settings.ManualOff = false;
        _settings.Save();
        _baseSeconds = null;
        RefreshAccounts();
        AddLog("Cuenta en uso: " + user);
        await _client.LogoutAsync();
        SaveSession();
        Kick(true);
    }

    private void RemoveAccount(string user)
    {
        var wasActive = user == _settings.User;
        _settings.Remove(user);
        _settings.Save();
        if (wasActive) _baseSeconds = null;
        RefreshAccounts();
        AddLog("Cuenta quitada: " + user);
        if (wasActive) Kick(true);
    }

    private bool _loadingWarn;
    private static readonly int[] WarnOptions = { 0, 5, 10, 15, 30 };

    /// <summary>Llena la lista desplegable y marca la opción guardada.</summary>
    private void RefreshWarn()
    {
        _loadingWarn = true;
        WarnBox.Items.Clear();
        foreach (var m in WarnOptions) WarnBox.Items.Add(m == 0 ? "Sin aviso" : m + " minutos");
        WarnBox.SelectedIndex = Math.Max(0, Array.IndexOf(WarnOptions, _settings.WarnMinutes));
        _loadingWarn = false;
    }

    private void Warn_Changed(object sender, SelectionChangedEventArgs e)
    {
        if (_loadingWarn || WarnBox.SelectedIndex < 0) return;
        _settings.WarnMinutes = WarnOptions[WarnBox.SelectedIndex];
        _settings.Save();
        _lowTime.Reset();
    }
}
