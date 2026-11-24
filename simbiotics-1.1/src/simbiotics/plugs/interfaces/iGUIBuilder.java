package simbiotics.plugs.interfaces;

import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.visualisation.graphics.render.GUIFrame;

/**
 * Created by jonny on 26/06/17.
 */
public interface iGUIBuilder <T> {
    void buildGUI(T renderer);
    void installDrawer(Drawer drawer);
    GUIFrame getFrame();

}
