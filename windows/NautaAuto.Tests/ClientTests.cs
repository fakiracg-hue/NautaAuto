using System.Net;
using NautaAuto.Core;
using Xunit;

public class ClientTests
{
    private const string Form = """
        <form id="formulario" action="/LoginServlet">
        <input type="hidden" name="CSRFHW" value="abc"><input type="hidden" name="wlanuserip" value="10.0.0.2"></form>
        """;

    private sealed class Fake(Queue<HttpResponseMessage> replies, List<Uri> seen) : HttpMessageHandler
    {
        protected override Task<HttpResponseMessage> SendAsync(HttpRequestMessage r, CancellationToken t)
        {
            seen.Add(r.RequestUri!);
            return Task.FromResult(replies.Dequeue());
        }
    }

    private static HttpResponseMessage Ok(string body) => new(HttpStatusCode.OK) { Content = new StringContent(body) };

    private static (NautaClient, List<Uri>) Create(params HttpResponseMessage[] replies)
    {
        var queue = new Queue<HttpResponseMessage>(replies);
        var seen = new List<Uri>();
        return (new NautaClient(_ => new Fake(queue, seen)), seen);
    }

    [Fact]
    public async Task LoginCorrecto()
    {
        var (client, _) = Create(Ok(Form), Ok("ATTRIBUTE_UUID=U9&CSRFHW=abc"), Ok("01:30:00"));
        var result = await client.LoginAsync("a@nauta.com.cu", "x");
        Assert.True(result.Ok);
        Assert.Equal("01:30:00", result.TimeLeft);
        Assert.Equal("U9", client.Session?.Uuid);
    }

    [Fact]
    public async Task ClaveErroneaNoSeReintenta()
    {
        var (client, _) = Create(Ok(Form), Ok("""alert("Contraseña incorrecta");"""));
        var result = await client.LoginAsync("a@nauta.com.cu", "x");
        Assert.False(result.Ok);
        Assert.False(result.Retryable);
    }

    [Fact]
    public async Task OtroHostSeBloquea()
    {
        var (client, seen) = Create(Ok(Form.Replace("/LoginServlet", "https://malo.example/x")));
        Assert.False((await client.LoginAsync("a@nauta.com.cu", "x")).Ok);
        Assert.Single(seen);
    }

    [Fact]
    public async Task Sonda204EsConectado()
    {
        var (client, _) = Create(new HttpResponseMessage(HttpStatusCode.NoContent));
        Assert.Equal(Status.Online, await client.CheckAsync());
    }

    [Fact]
    public void EsperaLimitada() => Assert.Equal(60, Portal.RetryDelay(int.MaxValue).TotalSeconds);
}
