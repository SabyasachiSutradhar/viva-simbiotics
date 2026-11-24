package simbiotics.library.models._ding;

import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.utils.orientation.Axis;
import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.plugs.interfaces.iGUIBuilder;
import simbiotics.visualisation.renderer.BoundaryDrawerStatic;

/**
 * Created by jonny on 26/06/17.
 */
public class DingGUI implements iGUIBuilder<ImageRenderer> {

    /** Generate the GUI **/
    public void buildGUI(ImageRenderer renderer){
        ColourSchemeManager.loadDefault();
        ColourSchemeManager.loadScheme(renderer.mode.equals("figure") ? "light" : "dark");

        // create the GUI and make it visible
        renderer.gui = new GUIFrame();
        renderer.gui.setVisible(true);

        // add the bacteria drawer
        renderer.gui.addDrawer(new BoundaryDrawerStatic(renderer.world_min, renderer.world_max), true);
        renderer.gui.addDrawer(new EncodingBacteriaDrawer(), true);
        //gui.addDrawer(new SliceDrawerStatic(), true);

        // position the GU
        GUIFrame.getCurrent().canvas.setCenter(Axis.X, -200);
        GUIFrame.getCurrent().canvas.setCenter(Axis.Y, 150);
        GUIFrame.getCurrent().canvas.setScale(0.50);
        GUIFrame.getCurrent().setSize(SimbioticsConfig.view_width, SimbioticsConfig.view_height);
    }

    @Override
    public void installDrawer(Drawer drawer){

    }

    @Override
    public GUIFrame getFrame(){
        return null;
    }
}
