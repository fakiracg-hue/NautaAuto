using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Security.Cryptography;
using System.Text.Json;
using NautaAuto.Core;

namespace NautaAuto.App;

/// <summary>Ajustes cifrados con DPAPI: solo los lee el mismo usuario de Windows.</summary>
public record Account(string User, string Password);

public class Settings
{
    public string User { get; set; } = "";
    public string Password { get; set; } = "";
    public bool AutoConnect { get; set; }
    /// <summary>Todas las cuentas guardadas. User y Password reflejan la que está en uso.</summary>
    public List<Account> Accounts { get; set; } = new();
    /// <summary>Minutos restantes a partir de los cuales se avisa (0 = sin aviso).</summary>
    public int WarnMinutes { get; set; } = 10;
    public bool Voice { get; set; } = true;
    /// <summary>El usuario pulsó Desconectar: no se reconecta hasta pulsar Conectar ahora.</summary>
    public bool ManualOff { get; set; }
    /// <summary>Código de activación guardado; se verifica contra este equipo en cada inicio.</summary>
    public string ActivationCode { get; set; } = "";
    [System.Text.Json.Serialization.JsonIgnore]
    public bool Activated => Core.Activation.IsValid(ActivationCode, DeviceInfo.DeviceId());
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
            var s = JsonSerializer.Deserialize<Settings>(bytes) ?? new();
            s.Normalize();
            return s;
        }
        catch (Exception e) when (e is IOException or CryptographicException or JsonException) { return new(); }
    }

    /// <summary>Migra el formato de una sola cuenta.</summary>
    private void Normalize()
    {
        if (Accounts.Count == 0 && Password != "") Accounts.Add(new Account(User, Password));
    }

    public int ActiveIndex => Accounts.FindIndex(a => a.User == User);

    public void SetActive(int index)
    {
        if (index < 0 || index >= Accounts.Count) { User = Password = ""; return; }
        User = Accounts[index].User;
        Password = Accounts[index].Password;
    }

    /// <summary>Agrega o actualiza una cuenta y la deja como la activa.</summary>
    public void Upsert(string user, string password)
    {
        var i = Accounts.FindIndex(a => a.User == user);
        if (i >= 0) Accounts[i] = new Account(user, password); else Accounts.Add(new Account(user, password));
        SetActive(Accounts.FindIndex(a => a.User == user));
    }

    public void Remove(string user)
    {
        var activeUser = User;
        Accounts.RemoveAll(a => a.User == user);
        SetActive(Math.Max(0, Accounts.FindIndex(a => a.User == activeUser)));
    }

    public void ClearAccounts()
    {
        Accounts.Clear();
        User = Password = "";
    }

    public void Save()
    {
        Directory.CreateDirectory(Path.GetDirectoryName(FilePath)!);
        var bytes = ProtectedData.Protect(JsonSerializer.SerializeToUtf8Bytes(this), null, DataProtectionScope.CurrentUser);
        File.WriteAllBytes(FilePath, bytes);
    }
}
