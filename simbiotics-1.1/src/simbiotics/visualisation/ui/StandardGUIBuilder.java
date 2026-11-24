/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.visualisation.ui;

import cx3dp.gui.physics.ShowTimers;
import cx3dp.gui.simulation.ShowObjectCount;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.plugs.interfaces.iGUIBuilder;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.*;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.visualisation.styles.GUIStyle;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 05/07/15.
 */
public class StandardGUIBuilder implements iGUIBuilder<GUIManager> {
    public HashMap<String, GUIStyle> gui_styles;
    public ArrayList<Drawer> drawers;
    public GUIFrame frame;

    /** DentalSchool simulation constructor **/
    public StandardGUIBuilder(){}

    /** Generate the GUI **/
    public void buildGUI(GUIManager manager){
        frame = new GUIFrame();

        // create default drawers
        // gui.addDrawer(new ConcentrationDrawerNumbers("nitrogen"), true);
        frame.addDrawer(new NodeDrawer(), false);
        buildBacteriaDrawers();
        buildChemicalDrawers();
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

        // create GUI units
        frame.addDialog(new ShowObjectCount(), true);
        frame.addDialog(new ShowTimers(), true);

        // set the GUI to be visible
        frame.setVisible(true);

        // position the GUI
        //GUIFrame.getCurrent().component.setCentery(150);
        // GUIFrame.getCurrent().component.setCenterx(-200);
        //GUIFrame.getCurrent().component.setScale(0.50);
        GUIFrame.getCurrent().setSize(SimbioticsConfig.view_width, SimbioticsConfig.view_height);
    }

    /** Generate bacteria species_list drawers **/
    public void buildBacteriaDrawers(){
        for(String s: World.getInstance().getCellSpecies())
            frame.addDrawer(new BacteriaDrawer(s), true);
    }

    /** Generate chemical species_list drawers **/
    public void buildChemicalDrawers(){
        ArrayList<String> chemical_species = World.getInstance().getChemicalSpecies();
        for(String s: chemical_species)
            frame.addDrawer(new ChemicalDrawer(s, s), false);
    }

    /** Install a new drawer **/
    public void installDrawer(Drawer drawer){
        if(drawers == null)
            drawers = new ArrayList<Drawer>();
        drawers.add(drawer);
    }

    /** Getters and setters **/
    public ArrayList<Drawer> getDrawers(){
        return drawers;
    }
    public GUIFrame getFrame(){
        return frame;
    }

}
