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

package simbiotics.visualisation.graphics.drawers;

import simbiotics.library.chemistry.Chemical;
import simbiotics.visualisation.graphics.render.GUIFrame;
import cx3dp.gui.Vector3d;
import cx3dp.physics.diffusion.AbstractDiffusionNode;
import simbiotics.core.model.World;
import cx3dp.spacialOrganisation.AbstractPartitionManager;
import cx3dp.spacialOrganisation.PartitionManagerResolver;

import java.awt.Color;
import java.awt.Graphics;
import java.text.DecimalFormat;

public class ConcentrationDrawerNumbers extends Drawer {


    private String chemical;
    private double max = Double.MIN_VALUE;
    private double lastmax;

    public ConcentrationDrawerNumbers(String name, String chemical){
        super();
        this.chemical = chemical;
        this.drawer_id = name;
    }

    public ConcentrationDrawerNumbers(String chemical){
        super();
        this.chemical = chemical;
        this.drawer_id = "conc. of " + chemical;
    }

    @Override
    public void draw(Graphics g){
        Color c = g.getColor();
        lastmax = max;
        max = Double.MIN_VALUE;
        g.setColor(c.black);
        for(AbstractPartitionManager pm : PartitionManagerResolver.I().getLocalPartitions())
            recursiveDrawTree(g, pm.getDiffusionNode());
        g.setColor(c);

    }

    private void recursiveDrawTree(Graphics g, AbstractDiffusionNode d2){


        if(!d2.isLeaf())
            for(AbstractDiffusionNode d : d2.getLocalSubnodes())
                recursiveDrawTree(g, d);

        else{
            DecimalFormat twoPlaces = new DecimalFormat("0.00");


            if(!d2.getChemicals().containsKey(chemical)) return;
            double concentration = d2.getChemicalConcentration(chemical);
            //drawString(new Vector3d(d2.getAddress().getCenter()), twoPlaces.format(concentration) + "");
            drawString(new Vector3d(d2.getAddress().getCenter()), concentration + "");
        }

    }

    public static void generateDrawerForEachChemical(){
        GUIFrame t = GUIFrame.getCurrent();
        if(t != null){
            for(Chemical s : World.getInstance().getChemicalMap().values()){
                t.addDrawer(new ConcentrationDrawerNumbers("Concentration Chem: " + s.getChemicalId(), s.getChemicalId()), false);
            }
        }
    }

}
