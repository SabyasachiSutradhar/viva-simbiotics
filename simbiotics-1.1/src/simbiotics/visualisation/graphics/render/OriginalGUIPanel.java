package simbiotics.visualisation.graphics.render;

import simbiotics.plugs.interfaces.iGUIPanelBuilder;
import simbiotics.visualisation.ui.KeyboardInterface;
import simbiotics.visualisation.ui.MouseInterface;

import javax.swing.*;
import java.awt.*;

/**
 * Created by jonny on 05/07/17.
 */
public class OriginalGUIPanel implements iGUIPanelBuilder {

    public JPanel buildGUIPanel(GUIFrame frame){

        JPanel gui_panel = new JPanel();

        if(gui_panel != null)
            return gui_panel;

        frame.canvas = new GUICanvas();

        gui_panel = new JPanel();
        gui_panel.setBackground(Color.WHITE);
        gui_panel.setPreferredSize(new Dimension(800, 800));
        gui_panel.setVisible(true);
        gui_panel.setLayout(new BorderLayout());
        gui_panel.add(new JTextField(), BorderLayout.NORTH);
        gui_panel.add(frame.canvas, BorderLayout.CENTER);

        MouseInterface m = new MouseInterface(frame.canvas);
        gui_panel.addMouseMotionListener(m);
        gui_panel.addMouseListener(m);
        gui_panel.addMouseWheelListener(m);

        KeyboardInterface k = new KeyboardInterface();
        return gui_panel;
    }
}
