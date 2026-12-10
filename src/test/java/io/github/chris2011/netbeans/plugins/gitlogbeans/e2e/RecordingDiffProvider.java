package io.github.chris2011.netbeans.plugins.gitlogbeans.e2e;

import java.io.IOException;
import java.io.Reader;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import javax.swing.JComponent;
import javax.swing.JLabel;
import org.netbeans.api.diff.StreamSource;
import org.netbeans.spi.diff.DiffControllerImpl;
import org.netbeans.spi.diff.DiffControllerProvider;

/** Stands in for the NetBeans diff tool and records what it was asked to show, as "before|after". */
public final class RecordingDiffProvider extends DiffControllerProvider {

    static final BlockingQueue<String> OPENED = new LinkedBlockingQueue<>();

    @Override
    public DiffControllerImpl createDiffController(StreamSource base, StreamSource modified) throws IOException {
        OPENED.add(text(base) + "|" + text(modified));
        return new DiffControllerImpl() {
            @Override public JComponent getJComponent() { return new JLabel("diff"); }
            @Override public int getDifferenceCount() { return 0; }
        };
    }

    @Override
    public DiffControllerImpl createEnhancedDiffController(StreamSource base, StreamSource modified)
            throws IOException {
        return createDiffController(base, modified);
    }

    private static String text(StreamSource source) throws IOException {
        StringBuilder text = new StringBuilder();
        try (Reader reader = source.createReader()) {
            for (int c; (c = reader.read()) >= 0;) text.append((char) c);
        }
        return text.toString();
    }
}
