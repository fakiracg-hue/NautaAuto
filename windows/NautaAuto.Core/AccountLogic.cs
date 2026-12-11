namespace NautaAuto.Core;

/// <summary>Formato de los usuarios de Nauta: usuario@nauta.com.cu, usuario@nauta.co.cu y usuario@nautaplus.</summary>
public static class UsernameFormat
{
    /// <summary>Las cuentas Nauta Plus (usuario@nautaplus) no tienen contador de tiempo.</summary>
    public static bool IsPlus(string user)
    {
        var at = user.IndexOf('@');
        return at >= 0 && user[(at + 1)..].StartsWith("nautaplus", StringComparison.OrdinalIgnoreCase);
    }

    private static readonly System.Text.RegularExpressions.Regex Valid =
        new(@"^[^@\s]+@(nauta\.(com|co)\.cu|nautaplus(\.(com|co)\.cu|\.cu)?)$");

    public static bool IsValid(string user) => Valid.IsMatch(user);
}

/// <summary>Elige la siguiente cuenta a probar cuando la actual se queda sin tiempo o saldo.</summary>
public static class AccountRotation
{
    /// <summary>Índice de la siguiente cuenta que aún no ha fallado, o null si ya fallaron todas.</summary>
    public static int? NextIndex(IReadOnlyList<string> names, int active, ISet<string> failed)
    {
        for (var step = 1; step < names.Count; step++)
        {
            var i = (active + step) % names.Count;
            if (!failed.Contains(names[i])) return i;
        }
        return null;
    }
}

/// <summary>Decide cuándo avisar de que queda poco tiempo: una sola vez por sesión.</summary>
public sealed class LowTime
{
    private bool _warned;

    /// <summary>true si hay que avisar ahora. thresholdMinutes = 0 desactiva el aviso.</summary>
    public bool Check(long? leftSeconds, int thresholdMinutes)
    {
        if (leftSeconds is not { } left || thresholdMinutes <= 0) return false;
        if (left > thresholdMinutes * 60L)
        {
            _warned = false; // vuelve a armarse si el tiempo sube (recarga o cuenta nueva)
            return false;
        }
        if (_warned) return false;
        _warned = true;
        return true;
    }

    public void Reset() => _warned = false;
}
