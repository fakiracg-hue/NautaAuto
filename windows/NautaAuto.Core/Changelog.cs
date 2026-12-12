using System.Text.RegularExpressions;

namespace NautaAuto.Core;

/// <summary>Una versión de la aplicación y lo que cambió en ella.</summary>
public sealed record Release(string Version, IReadOnlyList<string> Changes);

/// <summary>Historial de cambios, de la versión más reciente a la más antigua.</summary>
public static class Changelog
{
    public static readonly IReadOnlyList<Release> Releases = new Release[]
    {
        new("1.5.2", new[]
        {
            "Las cuentas Nauta Plus muestran el tiempo restante con el formato original del portal (HH:MM:SS)",
            "Error 28521199 «No se pudo autorizar al usuario»: se reintenta con sesión y conexión nuevas y se espera más entre intentos para no bloquear la cuenta",
        }),
        new("1.5.1", new[]
        {
            "Las cuentas Nauta Plus muestran el tiempo restante en días, horas, minutos y segundos",
            "El símbolo de infinito ahora es más pequeño",
        }),
        new("1.5.0", new[]
        {
            "Las cuentas Nauta Plus muestran un símbolo de infinito animado en lugar del contador",
            "Se muestra el número de versión y de compilación",
            "El registro de eventos aparece contraído",
            "Nueva sección con el historial de cambios",
            "Aviso por voz cuando la cuenta en uso se queda sin tiempo",
            "Activación por dispositivo: cada equipo necesita su propio código",
        }),
        new("1.4.0", new[]
        {
            "Soporte para usuarios usuario@nautaplus",
            "La selección del aviso de poco tiempo es una lista desplegable",
        }),
        new("1.3.0", new[]
        {
            "Varias cuentas con cambio automático cuando una se queda sin tiempo o saldo",
            "Aviso de poco tiempo con notificación y voz",
            "Acceso rápido desde el icono de la bandeja del sistema",
        }),
        new("1.2.0", new[] { "La desconexión es permanente: no se reconecta sola hasta pulsar «Conectar ahora»" }),
        new("1.1.0", new[] { "Nueva interfaz con el estilo de JCell" }),
        new("1.0.0", new[] { "Primera versión: conexión y reconexión automática al portal Nauta" }),
    };
}

/// <summary>Reconoce el aviso del portal de que la cuenta no tiene tiempo o saldo.</summary>
public static class Exhausted
{
    private static readonly Regex Pattern = new("saldo|tiempo|agot|insuficiente|sin fondos", RegexOptions.IgnoreCase);

    public static bool IsExhausted(string portalMessage) => Pattern.IsMatch(portalMessage);

    /// <summary>Frase para decir en voz alta cuando la cuenta en uso se quedó sin tiempo.</summary>
    public static string Phrase(string user, string? next) =>
        $"La cuenta {user} se quedó sin tiempo. " + (next != null ? $"Cambiando a la cuenta {next}" : "No hay más cuentas disponibles");
}
