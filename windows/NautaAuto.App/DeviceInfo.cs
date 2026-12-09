using Microsoft.Win32;
using NautaAuto.Core;

namespace NautaAuto.App;

/// <summary>Identificador de este equipo para la activación.</summary>
public static class DeviceInfo
{
    public static string DeviceId()
    {
        string raw;
        try
        {
            using var key = RegistryKey.OpenBaseKey(RegistryHive.LocalMachine, RegistryView.Registry64)
                .OpenSubKey(@"SOFTWARE\Microsoft\Cryptography");
            raw = key?.GetValue("MachineGuid") as string ?? System.Environment.MachineName;
        }
        catch { raw = System.Environment.MachineName; }
        return Activation.DeviceId(raw);
    }
}
