using System.Security.Cryptography;
using System.Text;

namespace Generador.Core;

/// <summary>Apps para las que se generan códigos. El identificador entra en el cálculo: un código no sirve en otra app.</summary>
public sealed record TargetApp(string Label, string Id)
{
    public static readonly TargetApp NautaAuto = new("NautaAuto", "NAUTAAUTO");
    public static readonly TargetApp JCellApn = new("JCell APN", "JCELLAPN");
    public static readonly TargetApp[] All = { NautaAuto, JCellApn };
    public override string ToString() => Label;
}

/// <summary>
/// Mismo algoritmo que las apps de JCell:
///  Código = 10 símbolos de HMAC-SHA256(clave, "JCELL|" + app + "|" + ID), formato XXXXX-XXXXX.
///  Símbolo = ALPHABET[byte % 32].
/// </summary>
public static class CodeGenerator
{
    private const string Alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    public static string CleanId(string input) => new(input.ToUpperInvariant().Where(char.IsLetterOrDigit).ToArray());

    /// <summary>Un ID válido tiene 8 símbolos del alfabeto.</summary>
    public static bool IsValidId(string input) => CleanId(input) is { Length: 8 } id && id.All(c => Alphabet.Contains(c));

    public static string FormatId(string input) { var c = CleanId(input); return c.Length == 8 ? $"{c[..4]}-{c[4..]}" : c; }

    public static string Generate(string secret, TargetApp app, string deviceId)
    {
        var mac = HMACSHA256.HashData(Encoding.UTF8.GetBytes(secret), Encoding.UTF8.GetBytes($"JCELL|{app.Id}|{CleanId(deviceId)}"));
        var s = new string(Enumerable.Range(0, 10).Select(i => Alphabet[mac[i] % 32]).ToArray());
        return $"{s[..5]}-{s[5..]}";
    }
}
