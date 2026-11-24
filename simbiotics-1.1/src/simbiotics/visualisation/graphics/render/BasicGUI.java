package simbiotics.visualisation.graphics.render;

import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.plugs.interfaces.iGUIBuilder;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.*;

import java.util.ArrayList;

/**
 * Created by jonny on 05/10/17.
 */
public class BasicGUI implements iGUIBuilder {
    public ArrayList<Drawer> drawers;
    public GUIFrame frame;

    public void buildGUI(Object renderer){
        frame = new GUIFrame();

        // create default drawers
        // gui.addDrawer(new ConcentrationDrawerNumbers("nitrogen"), true);
        frame.addDrawer(new NodeDrawer(), false);
        frame.addDrawer(new InteractionDrawer(), false);
        frame.addDrawer(new BoundariesDrawer(), true);
        frame.addDrawer(new PartitionDrawer(), false);
        frame.addDrawer(new OctreeDrawer(), false);
        frame.addDrawer(new AxisDrawer(World.getInstance().getMinBounds()[0]), false);
        frame.addDrawer(new AgentDrawer("eps"), false);

        // create custom drawers
        if(drawers != null)
            for(Drawer drawer: drawers)
                frame.addDrawer(drawer, true);

        // set the GUI to be visible
        frame.setVisible(true);
        GUIFrame.getCurrent().setSize(SimbioticsConfig.view_width, SimbioticsConfig.view_height);
    }

    public void installDrawer(Drawer drawer){
        if(drawers == null)
            drawers = new ArrayList<Drawer>();
        drawers.add(drawer);
    }


    @Override
    public GUIFrame getFrame(){
        return frame;
    }
}
