import java.io.File;
import java.util.Locale;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Gate G3 (ADR-0010): cobertura de linhas do relatório agregado do JaCoCo.
 *
 * <p>O JaCoCo não tem um `check` para o relatório agregado, então o limite é verificado aqui.
 * Executado pelo Maven (fase verify do módulo app) com o Java do próprio build:
 *
 * <pre>java scripts/CheckAggregateCoverage.java &lt;jacoco.xml&gt; &lt;minimo, ex.: 0.80&gt;</pre>
 *
 * <p>Falha fechada: relatório ausente ou sem contador LINE reprova (exit 1).
 */
public class CheckAggregateCoverage {

  public static void main(String[] args) throws Exception {
    if (args.length != 2) {
      System.err.println("uso: java CheckAggregateCoverage.java <jacoco.xml> <minimo>");
      System.exit(2);
    }
    File report = new File(args[0]);
    double minimum = Double.parseDouble(args[1]);
    if (!report.isFile()) {
      fail("relatório agregado não encontrado: " + report);
    }

    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    // O jacoco.xml declara um DOCTYPE com DTD externa; não há motivo para carregá-la.
    factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
    factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
    factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
    factory.setXIncludeAware(false);
    factory.setExpandEntityReferences(false);
    Document document = factory.newDocumentBuilder().parse(report);

    for (Node child = document.getDocumentElement().getFirstChild();
        child != null;
        child = child.getNextSibling()) {
      if (child instanceof Element counter
          && counter.getTagName().equals("counter")
          && counter.getAttribute("type").equals("LINE")) {
        long missed = Long.parseLong(counter.getAttribute("missed"));
        long covered = Long.parseLong(counter.getAttribute("covered"));
        double ratio = (double) covered / (missed + covered);
        String summary =
            String.format(
                Locale.ROOT,
                "G3 cobertura agregada de linhas: %.2f%% (%d/%d), mínimo %.2f%%",
                ratio * 100,
                covered,
                missed + covered,
                minimum * 100);
        if (ratio < minimum) {
          fail(summary);
        }
        System.out.println(summary);
        return;
      }
    }
    fail("contador LINE ausente no relatório: " + report);
  }

  private static void fail(String message) {
    System.err.println("[G3] FALHOU: " + message);
    System.exit(1);
  }
}
