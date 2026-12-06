using System.Security.Cryptography;
using System.Text;

namespace NautaAuto.Core;

/// <summary>Clave de activación. Solo se guarda su huella SHA-256, no la clave en claro.</summary>
public static class Activation
{
    private const string Hash = "a8d9f59dcdda70c7b1c8eab52020f6ead40fc9b9be6c9a992a4b2e7e42500841";

    public static bool IsValid(string input) =>
        Convert.ToHexString(SHA256.HashData(Encoding.UTF8.GetBytes(input.Trim().ToUpperInvariant())))
            .Equals(Hash, StringComparison.OrdinalIgnoreCase);
}
