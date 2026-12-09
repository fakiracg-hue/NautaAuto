using System.Reflection;
using System.Security.Cryptography;
using System.Text;

namespace NautaAuto.Core;

/// <summary>
/// Activación por dispositivo. Algoritmo común a todas las apps y generadores de JCell:
///  ID = 8 símbolos de SHA-256("JCELL-ID|" + idBruto), formato XXXX-XXXX.
///  Código = 10 símbolos de HMAC-SHA256(clave, "JCELL|" + app + "|" + ID), formato XXXXX-XXXXX.
///  Símbolo = ALPHABET[byte % 32].
/// </summary>
public static class Activation
{
    public const string AppId = "NAUTAAUTO";
    private const string Alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    /// <summary>Clave maestra incrustada al compilar (secreto ACTIVATION_SECRET; si falta, clave de desarrollo pública).</summary>
    public static string Secret { get; } =
        typeof(Activation).Assembly.GetCustomAttributes<AssemblyMetadataAttribute>()
            .FirstOrDefault(a => a.Key == "ActivationSecret")?.Value ?? "JCELL-DEV-KEY";

    private static string Symbols(byte[] bytes, int count) =>
        new(Enumerable.Range(0, count).Select(i => Alphabet[bytes[i] % 32]).ToArray());

    private static string Group(string s, int size) =>
        string.Join("-", Enumerable.Range(0, s.Length / size).Select(i => s.Substring(i * size, size)));

    private static string Clean(string s) => new(s.ToUpperInvariant().Where(char.IsLetterOrDigit).ToArray());

    public static string DeviceId(string raw) =>
        Group(Symbols(SHA256.HashData(Encoding.UTF8.GetBytes("JCELL-ID|" + raw)), 8), 4);

    public static string CodeFor(string deviceId, string? secret = null, string app = AppId)
    {
        var mac = HMACSHA256.HashData(Encoding.UTF8.GetBytes(secret ?? Secret), Encoding.UTF8.GetBytes($"JCELL|{app}|{Clean(deviceId)}"));
        return Group(Symbols(mac, 10), 5);
    }

    public static bool IsValid(string input, string deviceId, string? secret = null)
    {
        var given = Clean(input);
        return given.Length > 0 && given == Clean(CodeFor(deviceId, secret));
    }
}
