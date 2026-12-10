package com.rubi.fem.servicio;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.draw.LineSeparator;
import com.rubi.fem.modelo.Cuota;
import com.rubi.fem.modelo.Firma;
import com.rubi.fem.modelo.Prestamo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * RF-24: PDF del préstamo firmado. Incluye los datos del préstamo, el plan de pagos y,
 * por cada firmante, el nombre, la fecha y hora de la firma y el código usado.
 * Solo se genera cuando ya firmaron el empleado y el gerente (RN-08).
 */
@Service
public class PdfPrestamoServicio {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    // Identidad FEM: Índigo (principal), Carmesí (acento) y fondo índigo-50
    private static final Color INDIGO = new Color(0x2B, 0x26, 0x75);
    private static final Color CARMESI = new Color(0x7C, 0x01, 0x16);
    private static final Color FONDO = new Color(0xF3, 0xF2, 0xFC);

    private static final Font TITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, INDIGO);
    private static final Font SUBTITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
    private static final Font NORMAL = FontFactory.getFont(FontFactory.HELVETICA, 10);
    private static final Font NEGRITA = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
    private static final Font CHICA = FontFactory.getFont(FontFactory.HELVETICA, 8);
    private static final Font CHICA_NEGRITA = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);

    private final PrestamoServicio prestamos;

    public PdfPrestamoServicio(PrestamoServicio prestamos) {
        this.prestamos = prestamos;
    }

    @Transactional(readOnly = true)
    public byte[] generar(Long prestamoId) {
        Prestamo p = prestamos.buscar(prestamoId);
        List<Firma> firmadas = prestamos.firmas(prestamoId).stream().filter(Firma::isFirmada).toList();
        Firma empleado = firmadas.stream().filter(f -> f.getFirmante() == Firma.Firmante.EMPLEADO).findFirst().orElse(null);
        Firma gerente = firmadas.stream().filter(f -> f.getFirmante() == Firma.Firmante.GERENTE).findFirst().orElse(null);
        if (empleado == null || gerente == null)
            throw new ReglaNegocioException("El PDF firmado se genera cuando firman el empleado y el gerente");

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.LETTER, 50, 50, 50, 50);
        PdfWriter.getInstance(doc, salida);
        doc.addTitle("Préstamo #" + p.getId() + " firmado");
        doc.addAuthor("FEM - Fondo de Empleados");
        doc.open();

        doc.add(new Paragraph("FEM · Fondo de Empleados", TITULO));
        doc.add(new Paragraph("Documento de préstamo #" + p.getId() + " (pagaré y plan de pagos)", SUBTITULO));
        doc.add(new Paragraph("Generado el " + LocalDateTime.now().format(FECHA_HORA), CHICA));
        // Línea carmesí bajo el encabezado
        doc.add(new Chunk(new LineSeparator(2f, 100f, CARMESI, Element.ALIGN_CENTER, -4f)));
        doc.add(Chunk.NEWLINE);

        PdfPTable datos = new PdfPTable(new float[]{1.3f, 2f});
        datos.setWidthPercentage(100);
        fila(datos, "Deudor", p.getEmpleado().getNombreCompleto());
        fila(datos, "Documento", p.getEmpleado().getDocumento());
        fila(datos, "Cargo", p.getEmpleado().getCargo().getNombre());
        fila(datos, "Tipo de préstamo", p.getTipo().getNombre());
        fila(datos, "Monto", "$" + PrestamoServicio.pesos(p.getMonto()));
        fila(datos, "Plazo", p.getPlazoMeses() + " meses");
        fila(datos, "Tasa mensual", p.getTasaMensual().stripTrailingZeros().toPlainString().replace('.', ',') + " %");
        fila(datos, "Cuota fija mensual", "$" + PrestamoServicio.pesos(p.getCuotaMensual()));
        fila(datos, "Total de intereses", "$" + PrestamoServicio.pesos(p.getTotalIntereses()));
        fila(datos, "Descuento por nómina", p.isDescuentaNomina() ? "Sí" : "No");
        fila(datos, "Fecha de solicitud", p.getFechaSolicitud().format(FECHA));
        fila(datos, "Estado", p.getEstado().getEtiqueta());
        doc.add(datos);

        doc.add(Chunk.NEWLINE);
        doc.add(new Paragraph("El deudor se obliga a pagar al Fondo de Empleados FEM la suma indicada en "
                + p.getPlazoMeses() + " cuotas mensuales fijas de $" + PrestamoServicio.pesos(p.getCuotaMensual())
                + ", según el plan de pagos siguiente" + (p.isDescuentaNomina()
                ? ", y autoriza que las cuotas se descuenten de su nómina." : "."), NORMAL));
        doc.add(Chunk.NEWLINE);

        PdfPTable plan = new PdfPTable(new float[]{0.5f, 1.2f, 1.2f, 1.2f, 1.1f, 1.3f});
        plan.setWidthPercentage(100);
        plan.setHeaderRows(1);
        for (String t : new String[]{"#", "Vence", "Cuota", "Abono capital", "Interés", "Saldo"}) {
            PdfPCell c = new PdfPCell(new Phrase(t, CHICA_NEGRITA));
            c.setBackgroundColor(INDIGO);
            c.setPadding(4);
            plan.addCell(c);
        }
        for (Cuota q : p.getCuotas()) {
            celda(plan, String.valueOf(q.getNumero()), false);
            celda(plan, q.getFechaVencimiento().format(FECHA), false);
            celda(plan, "$" + PrestamoServicio.pesos(q.getValorCuota()), true);
            celda(plan, "$" + PrestamoServicio.pesos(q.getCapital()), true);
            celda(plan, "$" + PrestamoServicio.pesos(q.getInteres()), true);
            celda(plan, "$" + PrestamoServicio.pesos(q.getSaldoDespues()), true);
        }
        doc.add(plan);

        doc.add(Chunk.NEWLINE);
        doc.add(new Paragraph("Firmas electrónicas con código de un solo uso enviado por WhatsApp", SUBTITULO));
        PdfPTable firmas = new PdfPTable(2);
        firmas.setWidthPercentage(100);
        firmas.setSpacingBefore(6);
        firmas.addCell(bloqueFirma("EMPLEADO (deudor)", empleado));
        firmas.addCell(bloqueFirma("GERENTE DEL FONDO", gerente));
        doc.add(firmas);

        doc.close();
        return salida.toByteArray();
    }

    private static PdfPCell bloqueFirma(String rol, Firma f) {
        Paragraph texto = new Paragraph();
        texto.add(new Phrase(rol + "\n", NEGRITA));
        texto.add(new Phrase(f.getNombreFirmante() + "\n", NORMAL));
        texto.add(new Phrase("Firmado el: " + f.getFirmadoEl().format(FECHA_HORA) + "\n", NORMAL));
        texto.add(new Phrase("Código OTP: " + f.getCodigoOtp() + "\n", NORMAL));
        texto.add(new Phrase("Celular: " + f.getCelularOculto(), CHICA));
        PdfPCell c = new PdfPCell(texto);
        c.setPadding(10);
        c.setBackgroundColor(FONDO);
        return c;
    }

    private static void fila(PdfPTable t, String etiqueta, String valor) {
        PdfPCell a = new PdfPCell(new Phrase(etiqueta, NEGRITA));
        a.setBackgroundColor(FONDO);
        a.setPadding(4);
        t.addCell(a);
        PdfPCell b = new PdfPCell(new Phrase(valor, NORMAL));
        b.setPadding(4);
        t.addCell(b);
    }

    private static void celda(PdfPTable t, String valor, boolean numero) {
        PdfPCell c = new PdfPCell(new Phrase(valor, CHICA));
        c.setPadding(3);
        if (numero) c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        t.addCell(c);
    }

}
