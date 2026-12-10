package io.github.chris2011.netbeans.plugins.gitlogbeans.git;

import java.awt.Color;
import org.eclipse.jgit.revplot.PlotLane;

/** PlotLane subclass that carries a Color, assigned by ColoredCommitList. */
public class ColoredLane extends PlotLane {
    private static final long serialVersionUID = 1L;
    public Color color;
}
