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

import cx3dp.gui.Vector3d;
import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.spacialOrganisation.AbstractPartitionManager;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.render.GUIFrame;

import java.awt.*;

public class Chemical2DVoxelDrawer extends Drawer {


    public String chemical_id = "";
    private double max = Double.MIN_VALUE;
    private double lastmax;
    private Color colour;

    public Chemical2DVoxelDrawer(){
        super("chemical_colour_voxel2D");
    }
    public Chemical2DVoxelDrawer(String name, String chemical_id){
        this();
        this.chemical_id = chemical_id;
        this.drawer_id = name;
    }

    public Chemical2DVoxelDrawer(String chemical_id){
        this();
        this.chemical_id = chemical_id;
        this.drawer_id = "draw ex sub. " + chemical_id;
    }

    @Override
    public void draw(Graphics g){
        Color c = g.getColor();

        max = Double.MIN_VALUE;
        for(AbstractPartitionManager pm : PartitionManagerResolver.I().getLocalPartitions())
            recursiveDrawTree(g, pm.getDiffusionNode());

        g.setColor(c);
        lastmax = Math.max(lastmax, max);

    }

    private void recursiveDrawTree(Graphics g, AbstractDiffusionNode d2){

        if(!d2.isLeaf())
            for(AbstractDiffusionNode d : d2.getLocalSubnodes())
                recursiveDrawTree(g, d);

        else{
            System.out.println("A");
            if(!d2.getChemicals().containsKey(chemical_id)) return;
            System.out.println("B");
            if(!World.getInstance().getChemicalMap().containsKey(chemical_id)) return;
            System.out.println("C");
            Color col = World.getInstance().getChemicalMap().get(chemical_id).getColor();
            double concentration = d2.getChemicalConcentration(chemical_id);
            max = Math.max(max, concentration);
            int alpha = Math.min(255, (int)(255.0 / Math.pow(lastmax, 1.0 / 5.0) * Math.pow(concentration, 1.0 / 5.0)));
           /* if(concentration < 0.01) alpha = 0;
            else {
                if(alpha < 30)
                    alpha = 30;
            }*/

            /*double red = col.getRed() * (concentration / lastmax);
            double green = 255 * (concentration / lastmax);

            red = red > 255 ? 255 : red;
            red = red < 0 ? 0 : red;
            green = green > 255 ? 255 : green;
            green = green < 0 ? 0 : green;*/
            double red = col.getRed();
            double green = col.getGreen();
            double blue = col.getBlue();

            col = new Color((int)red, (int)green, (int)blue, alpha);
            g.setColor(col);

            int x = (int) d2.getAddress().getCenter()[0];
            int z = (int) d2.getAddress().getCenter()[2];
            int width = (int) d2.getAddress().getDimensions()[0];
            int height = (int) d2.getAddress().getDimensions()[2];
            drawRect(new Vector3d(d2.getAddress().getUpperLeftCornerFront()), new Vector3d(d2.getAddress().getLowerRightCornerBack()));
        }

    }

    public static void generateDrawerForEachChemical(){
        GUIFrame t = GUIFrame.getCurrent();
        if(t != null)
            for(Chemical s : World.getInstance().getChemicalMap().values())
                t.addDrawer(new Chemical2DVoxelDrawer("Drawer Chem: " + s.getChemicalId(), s.getChemicalId()), false);
    }

}
