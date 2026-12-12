using NautaAuto.Core;
using Xunit;

public class NewFeaturesTests
{
    [Theory]
    [InlineData("usuario@nautaplus", true)]
    [InlineData("Usuario@NautaPlus.cu", true)]
    [InlineData("usuario@nauta.com.cu", false)]
    [InlineData("usuario@nauta.co.cu", false)]
    [InlineData("", false)]
    public void ReconoceCuentasPlus(string user, bool plus) => Assert.Equal(plus, UsernameFormat.IsPlus(user));

    [Fact] public void ReconoceTiempoOSaldoAgotado()
    {
        Assert.True(Exhausted.IsExhausted("Portal: Su tarjeta no tiene saldo disponible"));
        Assert.True(Exhausted.IsExhausted("Se agotó el tiempo"));
        Assert.False(Exhausted.IsExhausted("Portal: Usuario o contraseña incorrecta"));
    }

    [Fact] public void LaFraseDeVozIndicaCuentaYCambio()
    {
        Assert.Equal("La cuenta a@nauta.com.cu se quedó sin tiempo. Cambiando a la cuenta b@nauta.com.cu",
            Exhausted.Phrase("a@nauta.com.cu", "b@nauta.com.cu"));
        Assert.EndsWith("No hay más cuentas disponibles", Exhausted.Phrase("a@nautaplus", null));
    }

    [Fact] public void ElHistorialVaDeLaMasRecienteALaMasAntigua()
    {
        var versions = Changelog.Releases.Select(r => r.Version).ToList();
        Assert.Equal(versions.Distinct().Count(), versions.Count);
        Assert.Equal("1.5.2", versions[0]);
        Assert.All(Changelog.Releases, r => Assert.NotEmpty(r.Changes));
    }
}
