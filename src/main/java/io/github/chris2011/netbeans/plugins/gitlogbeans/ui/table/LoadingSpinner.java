package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JComponent;
import javax.swing.Timer;
import javax.swing.UIManager;

/** Rotating loading indicator drawn in the look and feel's text color; animates only while visible. */
final class LoadingSpinner extends JComponent {

    private static final int SIZE = 32;
    private static final int SPOKES = 12;

    private int step;
    private final Timer timer = new Timer(80, e -> {
        step = (step + 1) % SPOKES;
        repaint();
    });

    LoadingSpinner() {
        setOpaque(false);
        Dimension size = new Dimension(SIZE, SIZE);
        setPreferredSize(size);
        setMaximumSize(size);
    }

    @Override
    public void setVisible(boolean visible) {
        super.setVisible(visible);
        if (visible) timer.start();
        else timer.stop();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.CAP_ROUND));
        Color base = UIManager.getColor("Label.foreground");
        if (base == null) base = getForeground();
        g2.translate(getWidth() / 2.0, getHeight() / 2.0);
        for (int i = 0; i < SPOKES; i++) {
            int age = (step - i + SPOKES) % SPOKES; // 0 = newest spoke, drawn darkest
            g2.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), 255 - age * 200 / SPOKES));
            g2.drawLine(0, -SIZE / 4, 0, -SIZE / 2 + 2);
            g2.rotate(2 * Math.PI / SPOKES);
        }
        g2.dispose();
    }
}
