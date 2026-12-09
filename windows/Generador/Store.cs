using System;
using System.Collections.Generic;
using System.IO;
using System.Security.Cryptography;
using System.Text.Json;

namespace Generador;

public sealed record Entry(string Client, string App, string DeviceId, string Code, DateTime Time)
{
    public override string ToString() => $"{App} · {(string.IsNullOrWhiteSpace(Client) ? "sin nombre" : Client)}   {DeviceId} → {Code}   {Time:dd/MM/yyyy HH:mm}";
}

/// <summary>Clave maestra e historial, cifrados con DPAPI (solo este usuario de Windows puede leerlos).</summary>
public sealed class Store
{
    public string Secret { get; set; } = "";
    public List<Entry> History { get; set; } = new();

    private static readonly string FilePath = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "JCellGenerador", "datos.bin");

    public static Store Load()
    {
        try
        {
            var bytes = ProtectedData.Unprotect(File.ReadAllBytes(FilePath), null, DataProtectionScope.CurrentUser);
            return JsonSerializer.Deserialize<Store>(bytes) ?? new();
        }
        catch { return new(); }
    }

    public void Save()
    {
        Directory.CreateDirectory(Path.GetDirectoryName(FilePath)!);
        File.WriteAllBytes(FilePath, ProtectedData.Protect(JsonSerializer.SerializeToUtf8Bytes(this), null, DataProtectionScope.CurrentUser));
    }
}
