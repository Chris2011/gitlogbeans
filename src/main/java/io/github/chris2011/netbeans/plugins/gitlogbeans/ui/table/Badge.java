package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table;

import java.awt.Color;

/** Represents a branch/tag badge pill in the commit message column. */
final class Badge {
    final String label;
    final Color  color;

    Badge(String label, Color color) {
        this.label = label;
        this.color = color;
    }
}
