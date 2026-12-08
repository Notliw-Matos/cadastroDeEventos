package domain.ports;

import domain.model.Certificado;

/** Porta de saída: o domínio pede "um PDF deste certificado" sem saber como ele é desenhado. */
public interface GeradorCertificadoPdf {
    byte[] gerar(Certificado certificado);
}
