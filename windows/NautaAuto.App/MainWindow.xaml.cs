using System;
using System.ComponentModel;
using System.Net;
using System.Net.Http;
using System.Net.Security;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Text.RegularExpressions;
using System.Threading;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Media;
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
    private CancellationTokenSource? _auto;
    private bool _exiting;

    public MainWindow()
    {
        InitializeComponent();
        _client = new NautaClient(CreateHandler) { Session = _settings.Session };
        UserBox.Text = _settings.User;
        AutoBox.IsChecked = _settings.AutoConnect;
        VoiceBox.IsChecked = _settings.Voice;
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

        if (_settings.AutoConnect) StartAuto();
    }

    private void Restore() { Show(); WindowState = WindowState.Normal; Activate(); }

    /// <summary>Con el modo automático, cerrar la ventana la deja junto al reloj.</summary>
    protected override void OnClosing(CancelEventArgs e)
    {
        if (!_exiting && _settings.AutoConnect) { e.Cancel = true; Hide(); return; }
        _auto?.Cancel();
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

    /// <summary>Certificado del sistema, o el fijado la primera vez. Un cambio no se acepta solo.</summary>
    private bool ValidateCertificate(object sender, X509Certificate? cert, X509Chain? chain, SslPolicyErrors errors)
    {
        if (cert == null) return false;
        if (errors == SslPolicyErrors.None) return true;
        if (sender is not SslStream { TargetHostName: "secure.etecsa.net" }) return false;
        var print = Convert.ToHexString(SHA256.HashData(cert.GetRawCertData()));
        if (_settings.CertPin == null) { _settings.CertPin = print; _settings.Save(); }
        return _settings.CertPin == print;
    }

    private void Show(string status, string color, string detail, string? time = null)
    {
        StatusText.Text = "● " + status;
        StatusText.Foreground = (SolidColorBrush)new BrushConverter().ConvertFromString(color)!;
        DetailText.Text = detail;
        Busy.Visibility = status == "Conectando" ? Visibility.Visible : Visibility.Collapsed;
        if (time != null) TimeText.Text = time;
        _tray.Text = "NautaAuto: " + status;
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
        LogList.Items.Insert(0, $"{DateTime.Now:HH:mm:ss}  {status}: {detail}");
        while (LogList.Items.Count > 100) LogList.Items.RemoveAt(100);
    }

    private void SaveSession() { _settings.Session = _client.Session; _settings.Save(); }

    /// <summary>Un ciclo de comprobación y login. Devuelve (conectado, se puede reintentar).</summary>
    private async Task<(bool, bool)> AttemptAsync()
    {
        switch (await _client.CheckAsync())
        {
            case Status.Online:
                Show("Conectado", "#00695C", "Hay Internet", await _client.TimeLeftAsync());
                return (true, true);
            case Status.Unreachable:
                Show("Error", "#BA1A1A", "Sin red o el portal no responde");
                return (false, true);
        }
        if (_settings.Password == "") { Show("Desconectado", "#5F6670", "Guarde sus credenciales"); return (false, false); }
        Show("Conectando", "#8A5100", "Iniciando sesión…");
        var result = await _client.LoginAsync(_settings.User, _settings.Password);
        SaveSession();
        if (result.Ok) Show("Conectado", "#00695C", result.Message, result.TimeLeft ?? "—");
        else Show("Error", "#BA1A1A", result.Message);
        return (result.Ok, result.Retryable);
    }

    /// <summary>Reintenta sin límite hasta reconectar.</summary>
    private async void StartAuto()
    {
        _auto?.Cancel();
        var source = _auto = new CancellationTokenSource();
        var failures = 0;
        try
        {
            while (!source.IsCancellationRequested)
            {
                var (connected, retry) = await AttemptAsync();
                if (!retry) { SetAuto(false); break; }
                failures = connected ? 0 : failures + 1;
                await Task.Delay(Portal.RetryDelay(failures), source.Token);
            }
        }
        catch (OperationCanceledException) { }
        catch (Exception e) { Show("Error", "#BA1A1A", "Fallo inesperado: " + e.GetType().Name); SetAuto(false); }
    }

    private void SetAuto(bool enabled)
    {
        _settings.AutoConnect = enabled;
        _settings.Save();
        AutoBox.IsChecked = enabled;
        if (enabled) StartAuto(); else _auto?.Cancel();
    }

    private async void Connect_Click(object sender, RoutedEventArgs e)
    {
        ConnectButton.IsEnabled = false;
        try { await AttemptAsync(); }
        finally { ConnectButton.IsEnabled = true; }
    }

    private async void Disconnect_Click(object sender, RoutedEventArgs e)
    {
        SetAuto(false); // si no, volvería a conectarse
        var ok = await _client.LogoutAsync();
        SaveSession();
        if (ok) Show("Desconectado", "#5F6670", "Sesión cerrada", "—");
        else Show("Error", "#BA1A1A", "No se pudo cerrar la sesión; use el portal en el navegador");
    }

    private void Voice_Click(object sender, RoutedEventArgs e)
    {
        _settings.Voice = VoiceBox.IsChecked == true;
        _settings.Save();
    }

    private void Auto_Click(object sender, RoutedEventArgs e) => SetAuto(AutoBox.IsChecked == true);

    private void Startup_Click(object sender, RoutedEventArgs e)
    {
        using var key = Registry.CurrentUser.CreateSubKey(RunKey);
        if (StartupBox.IsChecked == true) key.SetValue("NautaAuto", $"\"{Environment.ProcessPath}\"");
        else key.DeleteValue("NautaAuto", false);
    }

    private void Save_Click(object sender, RoutedEventArgs e)
    {
        var user = UserBox.Text.Trim().ToLowerInvariant();
        var password = PasswordBox.Password != "" ? PasswordBox.Password : user == _settings.User ? _settings.Password : "";
        if (!Regex.IsMatch(user, @"^[^@\s]+@nauta\.(com|co)\.cu$") || password == "")
        {
            Show("Error", "#BA1A1A", "Revise el usuario y la contraseña");
            return;
        }
        _settings.User = user;
        _settings.Password = password;
        _settings.Save();
        PasswordBox.Clear();
        Show("Desconectado", "#5F6670", "Credenciales guardadas cifradas");
    }

    private void Forget_Click(object sender, RoutedEventArgs e)
    {
        SetAuto(false);
        _settings.User = _settings.Password = "";
        _settings.CertPin = null;
        _settings.Save();
        UserBox.Clear();
        PasswordBox.Clear();
        Show("Desconectado", "#5F6670", "Datos borrados");
    }
}
