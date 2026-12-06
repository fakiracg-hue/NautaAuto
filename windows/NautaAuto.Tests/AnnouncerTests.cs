using NautaAuto.Core;
using Xunit;

public class AnnouncerTests
{
    [Fact]
    public void CaidaReconexionYConexionSeAnuncianUnaVez()
    {
        var a = new Announcer();
        Assert.Null(a.Next(Conn.Disconnected));
        Assert.Equal("Conectando", a.Next(Conn.Connecting));
        Assert.Equal("Conectado a Internet", a.Next(Conn.Connected));
        Assert.Null(a.Next(Conn.Connected));
        Assert.Equal("Conexión perdida", a.Next(Conn.Error));
        Assert.Equal("Reconectando", a.Next(Conn.Connecting));
        Assert.Null(a.Next(Conn.Error));
        Assert.Null(a.Next(Conn.Connecting));
        Assert.Equal("Conectado a Internet", a.Next(Conn.Connected));
    }
}
