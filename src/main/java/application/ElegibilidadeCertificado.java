package application;

/**
 * Resposta da pergunta "posso emitir meu certificado desta atividade?" (CA-08): quando não pode,
 * carrega a justificativa que o participante vai ler.
 */
public final class ElegibilidadeCertificado {
    private final boolean elegivel;
    private final String justificativa;

    private ElegibilidadeCertificado(boolean elegivel, String justificativa) {
        this.elegivel = elegivel;
        this.justificativa = justificativa;
    }

    public static ElegibilidadeCertificado elegivel() {
        return new ElegibilidadeCertificado(true, null);
    }

    public static ElegibilidadeCertificado inelegivel(String justificativa) {
        return new ElegibilidadeCertificado(false, justificativa);
    }

    public boolean isElegivel() { return elegivel; }
    public String getJustificativa() { return justificativa; }
}
