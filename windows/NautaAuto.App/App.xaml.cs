using System.Threading;
using System.Windows;

namespace NautaAuto.App;

public partial class App : System.Windows.Application
{
    private Mutex? _single;

    protected override void OnStartup(StartupEventArgs e)
    {
        // Una sola instancia: dos vigilantes harían logins simultáneos
        _single = new Mutex(true, "NautaAuto.SingleInstance", out var isNew);
        if (!isNew) { Shutdown(); return; }

        var settings = Settings.Load();
        if (!settings.Activated)
        {
            // La ventana de activación es la única abierta: no cerrar la app al terminar
            ShutdownMode = ShutdownMode.OnExplicitShutdown;
            var window = new ActivationWindow();
            if (window.ShowDialog() != true) { Shutdown(); return; }
            settings.ActivationCode = window.Code;
            settings.Save();
            ShutdownMode = ShutdownMode.OnLastWindowClose;
        }
        base.OnStartup(e);
    }
}
