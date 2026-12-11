using System;
using System.Linq;
using System.Reflection;

namespace NautaAuto.App;

/// <summary>Versión y número de compilación de esta aplicación.</summary>
public static class AppInfo
{
    public static string Version { get; } =
        typeof(AppInfo).Assembly.GetName().Version is { } v ? $"{v.Major}.{v.Minor}.{v.Build}" : "?";

    public static string Build { get; } =
        typeof(AppInfo).Assembly.GetCustomAttributes<AssemblyMetadataAttribute>()
            .FirstOrDefault(a => a.Key == "BuildNumber")?.Value ?? "1";

    public static string Text => $"Versión {Version} · compilación {Build}";
}
