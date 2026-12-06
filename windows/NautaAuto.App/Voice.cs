using System;
using System.Globalization;
using System.Speech.Synthesis;

namespace NautaAuto.App;

/// <summary>Voz del sistema: se busca una voz femenina en español; si no hay, la predeterminada.</summary>
public sealed class Voice : IDisposable
{
    private SpeechSynthesizer? _speech;

    public void Say(string text)
    {
        try
        {
            _speech ??= Create();
            _speech.SpeakAsync(text);
        }
        catch (Exception) { /* sin voz instalada: queda la notificación */ }
    }

    private static SpeechSynthesizer Create()
    {
        var s = new SpeechSynthesizer();
        try { s.SelectVoiceByHints(VoiceGender.Female, VoiceAge.NotSet, 0, new CultureInfo("es")); }
        catch (Exception)
        {
            try { s.SelectVoiceByHints(VoiceGender.Female); } catch (Exception) { }
        }
        return s;
    }

    public void Dispose() => _speech?.Dispose();
}
