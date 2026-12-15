package lk.kbka.idmaker;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.DeflaterOutputStream;

/** Minimal lossless PDF writer. Each side is a separate exact CR80-size page. */
final class CardPdf {
    private static final String W = "242.6456692913", H = "153.0141732283"; // 85.60 x 53.98 mm
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ArrayList<Integer> offsets = new ArrayList<>();
    private void ascii(String s) throws IOException { out.write(s.getBytes(StandardCharsets.US_ASCII)); }
    private void start(int id) throws IOException {
        if (id != offsets.size()+1) throw new IOException("Object order");
        offsets.add(out.size()); ascii(id+" 0 obj\n");
    }
    private void obj(int id,String value) throws IOException { start(id); ascii(value+"\nendobj\n"); }
    private void stream(int id,String dict,byte[] bytes) throws IOException {
        start(id); ascii("<< "+dict+" /Length "+bytes.length+" >>\nstream\n"); out.write(bytes); ascii("\nendstream\nendobj\n");
    }
    static byte[] write(int width,int height,byte[] front,byte[] back) throws IOException {
        if (front.length!=width*height*3 || back.length!=width*height*3) throw new IOException("Invalid RGB image");
        CardPdf p=new CardPdf(); p.ascii("%PDF-1.4\n"); p.out.write(new byte[]{37,(byte)226,(byte)227,(byte)207,(byte)211,10});
        p.obj(1,"<< /Type /Catalog /Pages 2 0 R >>");
        p.obj(2,"<< /Type /Pages /Count 2 /Kids [3 0 R 6 0 R] >>");
        byte[][] images={front,back};
        for(int i=0;i<2;i++) {
            int page=3+i*3, content=page+1, image=page+2;
            p.obj(page,"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 "+W+" "+H+"] /Resources << /XObject << /Card "+image+" 0 R >> >> /Contents "+content+" 0 R >>");
            p.stream(content,"",("q\n"+W+" 0 0 "+H+" 0 0 cm\n/Card Do\nQ\n").getBytes(StandardCharsets.US_ASCII));
            ByteArrayOutputStream compressed=new ByteArrayOutputStream();
            try(DeflaterOutputStream zip=new DeflaterOutputStream(compressed)){zip.write(images[i]);}
            p.stream(image,"/Type /XObject /Subtype /Image /Width "+width+" /Height "+height+" /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode",compressed.toByteArray());
        }
        int xref=p.out.size(); p.ascii("xref\n0 "+(p.offsets.size()+1)+"\n0000000000 65535 f \n");
        for(int pos:p.offsets)p.ascii(String.format(Locale.US,"%010d 00000 n \n",pos));
        p.ascii("trailer\n<< /Size "+(p.offsets.size()+1)+" /Root 1 0 R >>\nstartxref\n"+xref+"\n%%EOF\n");
        return p.out.toByteArray();
    }
}
