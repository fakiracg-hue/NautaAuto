using System.Net;

namespace NautaAuto.Core;

public record Session(string Username, string Uuid, string Csrf, string UserIp);
public enum Status { Online, NeedsLogin, Unreachable }
public record LoginResult(bool Ok, string Message, bool Retryable = true, string? TimeLeft = null, bool Generic = false);

/// <summary>Protocolo del portal. La contraseña nunca se registra.</summary>
public sealed class NautaClient
{
    private static readonly Uri PortalUri = new("https://secure.etecsa.net:8443/");
    private static readonly Uri ProbeUri = new("http://connectivitycheck.gstatic.com/generate_204");
    private readonly Func<CookieContainer, HttpMessageHandler> _handler;
    private readonly SemaphoreSlim _lock = new(1, 1);
    private HttpClient _http = null!;

    public Session? Session { get; set; }

    public NautaClient(Func<CookieContainer, HttpMessageHandler> handler)
    {
        _handler = handler;
        ResetCookies();
    }

    /// <summary>Cookies solo en memoria: se descartan con la sesión.</summary>
    private void ResetCookies() =>
        _http = new HttpClient(_handler(new CookieContainer())) { Timeout = TimeSpan.FromSeconds(20) };

    private static bool IsNetworkError(Exception e) =>
        e is HttpRequestException or TaskCanceledException or IOException;

    public async Task<Status> CheckAsync()
    {
        try
        {
            using var probe = await _http.GetAsync(ProbeUri);
            if (probe.StatusCode == HttpStatusCode.NoContent) return Status.Online;
        }
        catch (Exception e) when (IsNetworkError(e)) { /* se comprueba el portal */ }
        try
        {
            var page = await FetchAsync(PortalUri);
            return page.Code is >= 200 and < 300 ? Status.NeedsLogin : Status.Unreachable;
        }
        catch (SessionExpiredException) { Session = null; return Status.NeedsLogin; }
        catch (Exception e) when (IsNetworkError(e) || e is PortalException) { return Status.Unreachable; }
    }

    public async Task<LoginResult> LoginAsync(string user, string password)
    {
        await _lock.WaitAsync();
        try
        {
            var result = await LoginWithRenewalAsync(user, password);
            if (result is { Ok: false, Generic: true })
            {
                // Error 28521199: datos de sesión en conflicto o portal saturado. Un único reintento
                // con todo nuevo (cookies y sesión guardada) tras una breve pausa
                Session = null;
                await Task.Delay(GenericRetryPause);
                result = await LoginWithRenewalAsync(user, password);
            }
            return result;
        }
        catch (PortalException e) { return new(false, e.Message, Retryable: false); }
        catch (SessionExpiredException) { return new(false, "El portal cerró la sesión"); }
        catch (HttpRequestException e) when (e.InnerException is System.Security.Authentication.AuthenticationException)
        {
            return new(false, "El certificado del portal cambió o no es válido", Retryable: false);
        }
        catch (Exception e) when (IsNetworkError(e)) { return new(false, "El portal no responde"); }
        finally { _lock.Release(); }
    }

    /// <summary>Pausa antes del reintento con sesión nueva tras un error genérico del portal.</summary>
    public TimeSpan GenericRetryPause { get; set; } = TimeSpan.FromSeconds(2.5);

    private async Task<LoginResult> LoginWithRenewalAsync(string user, string password)
    {
        try { return await DoLoginAsync(user, password); }
        catch (SessionExpiredException) { Session = null; return await DoLoginAsync(user, password); }
    }

    private async Task<LoginResult> DoLoginAsync(string user, string password)
    {
        ResetCookies();
        var first = await FetchAsync(PortalUri);
        var form = Portal.ParseForm(first.Body, first.Url);
        if (form == null) return new(false, "No se reconoce el formulario del portal");

        var data = new Dictionary<string, string>(form.Hidden) { ["username"] = user, ["password"] = password };
        var page = await FetchAsync(form.Action, new FormUrlEncodedContent(data));
        var uuid = Portal.AttributeUuid(page.Body + " " + page.Url);
        if (uuid == null)
        {
            var alert = Portal.Alert(page.Body);
            if (alert != null) {
                var generic = Portal.IsGeneric(alert);
                return new(false, "Portal: " + alert + (generic ? " (error temporal del portal; se reintenta con sesión nueva)" : ""),
                    Retryable: !Portal.IsPermanent(alert), Generic: generic);
            }
            return page.Body.Contains("Logged in", StringComparison.OrdinalIgnoreCase)
                ? new(true, "Sesión iniciada", TimeLeft: Portal.Time(page.Body))
                : new(false, "Respuesta de login no reconocida");
        }
        Session = new Session(user, uuid, form.Hidden["CSRFHW"], form.Hidden["wlanuserip"]);
        return new(true, "Sesión iniciada", TimeLeft: await TimeLeftAsync());
    }

    private static Dictionary<string, string> SessionData(Session s) => new()
    {
        ["username"] = s.Username, ["ATTRIBUTE_UUID"] = s.Uuid, ["CSRFHW"] = s.Csrf, ["wlanuserip"] = s.UserIp,
    };

    public async Task<string?> TimeLeftAsync()
    {
        if (Session is not { } s) return null;
        try
        {
            var data = SessionData(s);
            data["op"] = "getLeftTime";
            var page = await FetchAsync(new Uri(PortalUri, "EtecsaQueryServlet"), new FormUrlEncodedContent(data));
            if (page.Body.Contains("errorop", StringComparison.OrdinalIgnoreCase)) { Session = null; return null; }
            return Portal.Time(page.Body);
        }
        catch (Exception e) when (IsNetworkError(e) || e is PortalException or SessionExpiredException) { return null; }
    }

    public async Task<bool> LogoutAsync()
    {
        await _lock.WaitAsync();
        try
        {
            if (Session is not { } s) return false;
            var query = string.Join("&", SessionData(s).Select(p => $"{p.Key}={Uri.EscapeDataString(p.Value)}"));
            var page = await FetchAsync(new Uri(PortalUri, "LogoutServlet?" + query));
            if (!page.Body.Contains("SUCCESS", StringComparison.OrdinalIgnoreCase)) return false;
            Session = null;
            return true;
        }
        catch (Exception e) when (IsNetworkError(e) || e is PortalException or SessionExpiredException) { return false; }
        finally { _lock.Release(); }
    }

    private record Page(Uri Url, string Body, int Code);

    /// <summary>Petición con redirecciones validadas: nada sale fuera del portal.</summary>
    private async Task<Page> FetchAsync(Uri url, HttpContent? content = null)
    {
        for (var hop = 0; hop < 6; hop++)
        {
            if (url.Scheme != "https" || url.Host != PortalUri.Host || url.Port != PortalUri.Port)
                throw new PortalException("Destino no autorizado: " + url.Host);
            if (url.AbsolutePath.EndsWith("logout.html")) throw new SessionExpiredException();
            using var request = new HttpRequestMessage(content == null ? HttpMethod.Get : HttpMethod.Post, url) { Content = content };
            using var response = await _http.SendAsync(request);
            var code = (int)response.StatusCode;
            if (code is < 300 or >= 400 || response.Headers.Location is not { } location)
                return new Page(url, await response.Content.ReadAsStringAsync(), code);
            if (code is 307 or 308) throw new PortalException("Redirección no admitida");
            url = new Uri(url, location);
            content = null; // la contraseña nunca se reenvía
        }
        throw new HttpRequestException("Demasiadas redirecciones");
    }

    private sealed class PortalException(string message) : Exception(message);
    private sealed class SessionExpiredException : Exception;
}
