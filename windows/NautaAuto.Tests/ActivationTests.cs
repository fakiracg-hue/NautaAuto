using NautaAuto.Core;
using Xunit;

public class ActivationTests
{
    private const string Secret = "TEST-SECRET-KEY";

    // Vectores generados con una implementación de referencia independiente (Python)
    [Fact] public void IdCoincideConReferencia()
    {
        Assert.Equal("6WTF-M6WG", Activation.DeviceId("a1b2c3d4e5f60718"));
        Assert.Equal("JUP3-XMM8", Activation.DeviceId("MACHINE-GUID-0001"));
    }

    [Fact] public void CodigoCoincideConReferencia()
    {
        Assert.Equal("SHZLR-LYB4J", Activation.CodeFor("6WTF-M6WG", Secret));
        Assert.Equal("JWA8K-4PUVH", Activation.CodeFor("JUP3-XMM8", Secret));
        Assert.Equal("SNC6L-32UKV", Activation.CodeFor("6WTF-M6WG", Secret, "JCELLAPN"));
    }

    [Fact] public void AceptaSinImportarFormato()
    {
        Assert.True(Activation.IsValid("shzlr-lyb4j", "6WTF-M6WG", Secret));
        Assert.True(Activation.IsValid("  SHZLRLYB4J ", "6WTF-M6WG", Secret));
    }

    [Fact] public void NoSirveEnOtroDispositivoNiConOtraClave()
    {
        Assert.False(Activation.IsValid("SHZLR-LYB4J", "JUP3-XMM8", Secret));
        Assert.False(Activation.IsValid("SHZLR-LYB4J", "6WTF-M6WG", "OTRA"));
        Assert.False(Activation.IsValid("", "6WTF-M6WG", Secret));
    }
}
