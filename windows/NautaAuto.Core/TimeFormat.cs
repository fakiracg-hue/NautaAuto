namespace NautaAuto.Core;

/// <summary>Conversión entre "HH:MM:SS" y segundos para el contador local del tiempo restante.</summary>
public static class TimeFormat
{
    public static long? Parse(string? text)
    {
        var p = (text ?? "").Trim().Split(':');
        if (p.Length != 3 || !long.TryParse(p[0], out var h) || !long.TryParse(p[1], out var m) || !long.TryParse(p[2], out var s))
            return null;
        return h * 3600 + m * 60 + s;
    }

    /// <summary>Días, horas, minutos y segundos (Nauta Plus): "12d 05h 03m 09s".</summary>
    public static string FormatDhms(long seconds)
    {
        var t = Math.Max(0, seconds);
        return $"{t / 86400}d {t % 86400 / 3600:00}h {t % 3600 / 60:00}m {t % 60:00}s";
    }

    public static string Format(long seconds)
    {
        var t = Math.Max(0, seconds);
        return $"{t / 3600:00}:{t % 3600 / 60:00}:{t % 60:00}";
    }
}
