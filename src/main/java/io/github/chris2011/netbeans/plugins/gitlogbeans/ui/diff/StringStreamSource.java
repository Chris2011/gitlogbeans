package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.diff;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.io.Writer;
import org.netbeans.api.diff.Difference;
import org.netbeans.api.diff.StreamSource;

/**
 * A read-only {@link StreamSource} backed by an in-memory {@link String}.
 */
final class StringStreamSource extends StreamSource {

    private final String name;
    private final String title;
    private final String mimeType;
    private final String content;

    StringStreamSource(String name, String title, String mimeType, String content) {
        this.name     = name;
        this.title    = title;
        this.mimeType = mimeType;
        this.content  = content != null ? content : "";
    }

    @Override public String getName()     { return name; }
    @Override public String getTitle()    { return title; }
    @Override public String getMIMEType() { return mimeType; }
    @Override public boolean isEditable() { return false; }

    @Override
    public Reader createReader() throws IOException {
        return new StringReader(content);
    }

    @Override
    public Writer createWriter(Difference[] conflicts) throws IOException {
        return null; // read-only
    }
}
