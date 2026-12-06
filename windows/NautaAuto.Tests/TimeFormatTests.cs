using NautaAuto.Core;
using Xunit;

public class TimeFormatTests
{
    [Fact] public void ConvierteEnAmbosSentidos() { Assert.Equal(5400, TimeFormat.Parse("01:30:00")); Assert.Equal("01:30:00", TimeFormat.Format(5400)); }
    [Fact] public void DatosInvalidos() { Assert.Null(TimeFormat.Parse("—")); Assert.Equal("00:00:00", TimeFormat.Format(-3)); }
}
