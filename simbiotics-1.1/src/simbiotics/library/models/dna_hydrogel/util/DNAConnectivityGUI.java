package simbiotics.library.models.dna_hydrogel.util;

import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.interfaces.iGUIBuilder;
import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.library.models._ding.ImageRenderer;
import simbiotics.visualisation.renderer.BoundaryDrawerStatic;

/**
 * Created by jonny on 26/06/17.
 */
public class DNAConnectivityGUI implements iGUIBuilder<ImageRenderer> {

    public void buildGUI(ImageRenderer renderer){
        ColourSchemeManager.loadDefault();
        ColourSchemeManager.loadScheme(renderer.mode.equals("figure") ? "light" : "dark");

        // create the GUI and make it visible
        renderer.gui = new GUIFrame();
        renderer.gui.setVisible(true);

        // add the bacteria drawer
        renderer.gui.addDrawer(new BoundaryDrawerStatic(renderer.world_min, renderer.world_max), true);
        renderer.gui.addDrawer(new DNAConnectivityDrawer(), true);
        //gui.addDrawer(new SliceDrawerStatic(), true);

        // position the GU
        GUIFrame.getCurrent().canvas.setCenter(Axis.X, -200);
        GUIFrame.getCurrent().canvas.setCenter(Axis.Y, 150);
        GUIFrame.getCurrent().canvas.setScale(0.50);
        GUIFrame.getCurrent().setSize(SimbioticsConfig.view_width, SimbioticsConfig.view_height);
    }

    @Override
    public GUIFrame getFrame(){
        return null;
    }

    @Override
    public void installDrawer(Drawer drawer){

    }
}
