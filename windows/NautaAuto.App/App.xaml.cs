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
        base.OnStartup(e);
    }
}
