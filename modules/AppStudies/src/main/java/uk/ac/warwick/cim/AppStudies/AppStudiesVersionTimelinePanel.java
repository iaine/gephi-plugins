package uk.ac.warwick.cim.AppStudies;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JPanel;

/** Draws one tick per imported version, labelled with the readable version. */
public class AppStudiesVersionTimelinePanel extends JPanel {

    private final AppStudiesVersionIndex versionIndex;

    public AppStudiesVersionTimelinePanel(AppStudiesVersionIndex index) {
        this.versionIndex = index;
        setPreferredSize(new Dimension(600, 80));
        setBackground(Color.WHITE);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int width = getWidth();
        int height = getHeight();
        int axisY = height / 2;

        if (versionIndex == null || versionIndex.isEmpty()) {
            g2.setColor(Color.GRAY);
            g2.drawString("No versions imported yet", 12, axisY);
            return;
        }

        Double[] values = versionIndex.getValues().toArray(new Double[0]);
        double min = values[0];
        double max = values[values.length - 1];
        double span = (max - min);

        g2.setColor(Color.LIGHT_GRAY);
        g2.drawLine(20, axisY, width - 20, axisY);

        FontMetrics fm = g2.getFontMetrics(getFont().deriveFont(Font.PLAIN, 11f));

        for (double value : values) {
            int x = (span == 0) ? width / 2
                    : 20 + (int) ((value - min) / span * (width - 40));

            g2.setColor(new Color(0x33, 0x66, 0x99));
            g2.fillOval(x - 3, axisY - 3, 6, 6);
            g2.drawLine(x, axisY, x, axisY + 8);

            String label = versionIndex.getLabel(value);
            int labelWidth = fm.stringWidth(label);
            g2.setColor(Color.DARK_GRAY);
            g2.drawString(label, x - labelWidth / 2, axisY + 22);
        }
    }

    public void refresh() {
        revalidate();
        repaint();
    }
}
