using NautaAuto.Core;
using Xunit;

public class AccountLogicTests
{
    [Theory]
    [InlineData("prueba@nauta.com.cu", true)]
    [InlineData("prueba@nauta.co.cu", true)]
    [InlineData("prueba@nautaplus", true)]
    [InlineData("prueba@nauta", false)]
    [InlineData("prueba@gmail.com", false)]
    [InlineData("@nautaplus", false)]
    [InlineData("pru eba@nautaplus", false)]
    public void FormatoDeUsuario(string user, bool valido) => Assert.Equal(valido, UsernameFormat.IsValid(user));

    private static readonly string[] Names = { "a@nauta.com.cu", "b@nauta.com.cu", "c@nauta.com.cu" };

    [Fact]
    public void SaltaLasCuentasQueYaFallaron()
    {
        Assert.Equal(1, AccountRotation.NextIndex(Names, 0, new HashSet<string> { "a@nauta.com.cu" }));
        Assert.Equal(2, AccountRotation.NextIndex(Names, 0, new HashSet<string> { "a@nauta.com.cu", "b@nauta.com.cu" }));
        Assert.Equal(0, AccountRotation.NextIndex(Names, 2, new HashSet<string> { "c@nauta.com.cu" }));
    }

    [Fact]
    public void NuloSiFallaronTodasOHaySoloUna()
    {
        Assert.Null(AccountRotation.NextIndex(Names, 1, new HashSet<string>(Names)));
        Assert.Null(AccountRotation.NextIndex(new[] { "a@nauta.com.cu" }, 0, new HashSet<string> { "a@nauta.com.cu" }));
        Assert.Null(AccountRotation.NextIndex(Array.Empty<string>(), 0, new HashSet<string>()));
    }

    [Fact]
    public void AvisaUnaSolaVezYSeRearma()
    {
        var l = new LowTime();
        Assert.False(l.Check(1200, 10));
        Assert.True(l.Check(599, 10));
        Assert.False(l.Check(300, 10));
        Assert.False(l.Check(7200, 10)); // recarga
        Assert.True(l.Check(500, 10));
    }

    [Fact]
    public void SinAvisoSiEstaApagadoODesconocido()
    {
        var l = new LowTime();
        Assert.False(l.Check(10, 0));
        Assert.False(l.Check(null, 10));
    }
}
