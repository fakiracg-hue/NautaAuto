using Generador.Core;
using Xunit;

public class CodeGeneratorTests
{
    private const string Secret = "TEST-SECRET-KEY";

    // Vectores generados con una implementación de referencia independiente (Python),
    // los mismos que usan las pruebas de NautaAuto y JCell APN.
    [Fact] public void CodigosCoincidenConLaReferencia()
    {
        Assert.Equal("SHZLR-LYB4J", CodeGenerator.Generate(Secret, TargetApp.NautaAuto, "6WTF-M6WG"));
        Assert.Equal("JWA8K-4PUVH", CodeGenerator.Generate(Secret, TargetApp.NautaAuto, "JUP3-XMM8"));
        Assert.Equal("SNC6L-32UKV", CodeGenerator.Generate(Secret, TargetApp.JCellApn, "6WTF-M6WG"));
        Assert.Equal("CYR2Y-5XPQ4", CodeGenerator.Generate(Secret, TargetApp.JCellApn, "JUP3-XMM8"));
    }

    [Fact] public void ElIdAdmiteMinusculasYSinGuion()
    {
        Assert.Equal("SHZLR-LYB4J", CodeGenerator.Generate(Secret, TargetApp.NautaAuto, "6wtf m6wg"));
        Assert.True(CodeGenerator.IsValidId("6wtf-m6wg"));
        Assert.Equal("6WTF-M6WG", CodeGenerator.FormatId("6wtfm6wg"));
    }

    [Fact] public void RechazaIdsInvalidos()
    {
        Assert.False(CodeGenerator.IsValidId(""));
        Assert.False(CodeGenerator.IsValidId("6WTF-M6W"));
        Assert.False(CodeGenerator.IsValidId("6WTF-M6W0")); // 0 no existe en el alfabeto
    }
}
