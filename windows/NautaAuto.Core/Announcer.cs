namespace NautaAuto.Core;

public enum Conn { Connected, Connecting, Disconnected, Error }

/// <summary>Frase a anunciar en cada cambio de estado: una por cambio y "reconectando" una vez por caída.</summary>
public sealed class Announcer
{
    private Conn? _last;
    private bool _wasConnected, _reconnecting;

    public string? Next(Conn now)
    {
        var prev = _last;
        _last = now;
        if (now == prev) return null;
        switch (now)
        {
            case Conn.Connected:
                _wasConnected = true;
                _reconnecting = false;
                return prev == null ? null : "Conectado a Internet";
            case Conn.Connecting:
                if (_reconnecting) return null;
                _reconnecting = true;
                return prev == Conn.Connected ? "Se perdió la conexión. Reconectando"
                    : _wasConnected ? "Reconectando" : "Conectando";
            default:
                if (prev != Conn.Connected) return null;
                _reconnecting = false;
                return "Conexión perdida";
        }
    }
}
