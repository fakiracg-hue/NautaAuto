using NautaAuto.Core;
using Xunit;

public class ActivationTests
{
    [Fact] public void AceptaLaClave() { Assert.True(Activation.IsValid("A900919D")); Assert.True(Activation.IsValid(" a900919d ")); }
    [Fact] public void RechazaOtras() { Assert.False(Activation.IsValid("")); Assert.False(Activation.IsValid("A900919E")); }
}
