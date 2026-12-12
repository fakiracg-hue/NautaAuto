using System.Text.RegularExpressions;
using AngleSharp.Html.Parser;

namespace NautaAuto.Core;

public record LoginForm(Uri Action, Dictionary<string, string> Hidden);

/// <summary>Análisis del HTML del portal.</summary>
public static class Portal
{
    public static LoginForm? ParseForm(string html, Uri baseUri)
    {
        var doc = new HtmlParser().ParseDocument(html);
        var form = doc.QuerySelector("form#formulario")
            ?? doc.QuerySelectorAll("form").FirstOrDefault(f => f.QuerySelector("input[name=CSRFHW]") != null);
        var action = form?.GetAttribute("action");
        if (form == null || string.IsNullOrEmpty(action)) return null;
        var hidden = new Dictionary<string, string>();
        foreach (var input in form.QuerySelectorAll("input[type=hidden][name]"))
            hidden[input.GetAttribute("name")!] = input.GetAttribute("value") ?? "";
        if (!hidden.TryGetValue("CSRFHW", out var csrf) || csrf == "" || !hidden.ContainsKey("wlanuserip")) return null;
        return new LoginForm(new Uri(baseUri, action), hidden);
    }

    private static string? Group(string text, string pattern)
    {
        var m = Regex.Match(text, pattern);
        return m.Success ? m.Groups[1].Value : null;
    }

    public static string? AttributeUuid(string text) => Group(text, "ATTRIBUTE_UUID=([A-Za-z0-9]+)");
    public static string? Time(string text) => Group(text, @"\b(\d{1,4}:[0-5]\d:[0-5]\d)\b");
    public static string? Alert(string html) => Group(html, @"alert\(\s*[""'](.+?)[""']\s*\)");

    /// <summary>Errores que no se arreglan reintentando.</summary>
    public static bool IsPermanent(string message) =>
        Regex.IsMatch(message, "incorrect|saldo|no existe|bloquead", RegexOptions.IgnoreCase);

    /// <summary>Error genérico de autorización (p. ej. 28521199): transitorio.</summary>
    public static bool IsGeneric(string message) =>
        Regex.IsMatch(message, "28521199|no se pudo autorizar", RegexOptions.IgnoreCase);

    /// <summary>Espera entre intentos: 5, 10, 20, 40, 60 s. Conectado: 30 s.</summary>
    public static TimeSpan RetryDelay(int failures) =>
        TimeSpan.FromSeconds(failures <= 0 ? 30 : Math.Min(5 << Math.Min(failures - 1, 4), 60));
}
