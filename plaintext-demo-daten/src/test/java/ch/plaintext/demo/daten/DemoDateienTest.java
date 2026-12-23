package ch.plaintext.demo.daten;

import ch.plaintext.ablagen.DateiAblage;
import ch.plaintext.drawio.entity.Diagramm;
import ch.plaintext.drawio.entity.DrawioEinstellung;
import ch.plaintext.drawio.repository.DiagrammRepository;
import ch.plaintext.drawio.repository.DrawioEinstellungRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Karte 3032: sample files and the sample diagram for both mandates, idempotent. */
class DemoDateienTest {

    private static final Map<String, String> TEXT_IM_BILD = Map.of("plaintext-root overview", "Your module",
            "Bike shop overview", "Customer", "Online shop", "Cart", "Workshop", "Spare parts", "Order process", "Invoice");

    @Test
    void writesSamplesOnceForBothMandates(@TempDir Path tmp) throws Exception {
        DemoAblagenRegister register = new DemoAblagenRegister(tmp.toString());
        DrawioEinstellungRepository einstellungen = mock(DrawioEinstellungRepository.class);
        DiagrammRepository diagramme = mock(DiagrammRepository.class);
        DemoDateien d = new DemoDateien(register, einstellungen, diagramme);
        d.fill();

        DateiAblage a = register.ablage(DemoAblagenRegister.NOTIZEN).orElseThrow();
        for (String f : DemoDateien.DATEIEN) {
            assertThat(a.lies("files/root/" + f)).as(f).isNotEmpty();
        }
        ArgumentCaptor<DrawioEinstellung> e = ArgumentCaptor.forClass(DrawioEinstellung.class);
        verify(einstellungen, times(2)).save(e.capture());
        assertThat(e.getAllValues()).extracting(DrawioEinstellung::getMandat).containsExactly("default", "extra");
        assertThat(e.getAllValues()).allMatch(x -> DemoAblagenRegister.NOTIZEN.equals(x.getAblageName()));
        ArgumentCaptor<Diagramm> g = ArgumentCaptor.forClass(Diagramm.class);
        verify(diagramme, times(10)).save(g.capture());
        assertThat(g.getAllValues()).filteredOn(x -> "extra".equals(x.getMandat()) && DemoDateien.PROJEKT.equals(x.getProjekt()))
                .extracting(Diagramm::getStockwerk).containsExactly("kontext", "baustein", "baustein", "detail");
        for (Diagramm x : g.getAllValues()) {
            assertThat(new String(a.lies(x.getBildPfad()), StandardCharsets.UTF_8)).contains("<svg", TEXT_IM_BILD.get(x.getName()));
            assertThat(x.getPfad()).startsWith("drawio/" + x.getMandat() + "/").endsWith(".drawio");
        }

        when(einstellungen.findFirstByMandatAndDeletedFalseOrderByIdAsc(anyString())).thenReturn(Optional.of(new DrawioEinstellung()));
        when(diagramme.findByPfadAndMandatAndDeletedFalse(anyString(), anyString())).thenReturn(Optional.of(new Diagramm()));
        d.fill();
        verify(einstellungen, times(2)).save(any());
        verify(diagramme, times(10)).save(any());
    }

    @Test
    void theFilesOwnerHasTheRole() {
        assertThat(DemoDatenLoader.USERS.get(DemoDateien.DATEIEN_VON).roles()).contains("files");
        assertThat(DemoDatenLoader.USERS.get("user").roles()).contains("drawio");
    }
}
