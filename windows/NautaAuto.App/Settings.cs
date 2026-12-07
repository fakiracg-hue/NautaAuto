using System;
using System.IO;
using System.Security.Cryptography;
using System.Text.Json;
using NautaAuto.Core;

namespace NautaAuto.App;

/// <summary>Ajustes cifrados con DPAPI: solo los lee el mismo usuario de Windows.</summary>
public class Settings
{
    public string User { get; set; } = "";
    public string Password { get; set; } = "";
    public bool AutoConnect { get; set; }
    public bool Voice { get; set; } = true;
    /// <summary>El usuario pulsó Desconectar: no se reconecta hasta pulsar Conectar ahora.</summary>
    public bool ManualOff { get; set; }
    public bool Activated { get; set; }
    public bool StartupConfigured { get; set; }
    public string? CertPin { get; set; }
    public Session? Session { get; set; }

    private static readonly string FilePath = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "NautaAuto", "settings.bin");

    public static Settings Load()
    {
        try
        {
            var bytes = ProtectedData.Unprotect(File.ReadAllBytes(FilePath), null, DataProtectionScope.CurrentUser);
            return JsonSerializer.Deserialize<Settings>(bytes) ?? new();
        }
        catch (Exception e) when (e is IOException or CryptographicException or JsonException) { return new(); }
    }

    public void Save()
    {
        Directory.CreateDirectory(Path.GetDirectoryName(FilePath)!);
        var bytes = ProtectedData.Protect(JsonSerializer.SerializeToUtf8Bytes(this), null, DataProtectionScope.CurrentUser);
        File.WriteAllBytes(FilePath, bytes);
    }
}
