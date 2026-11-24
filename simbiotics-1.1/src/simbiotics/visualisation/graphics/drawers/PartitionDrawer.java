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

import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.PartitionAddress;

import java.awt.Color;
import java.awt.Graphics;

public class PartitionDrawer extends Drawer {

    /** Constructors **/
    public PartitionDrawer(){
        super();
        this.drawer_id = "Partitions";
    }

    /** Draw the partitions **/
    public void draw(Graphics g){
        synchronized(g){
            Color c = g.getColor();
            g.setColor(ColourSchemeManager.partition_colour);
            for(PartitionAddress pm : PartitionManagerResolver.I().getLocalPartitionAddresses()){
                recursiveDrawTree(g, pm);
            }
            g.setColor(c);
        }
    }

    /** Recursively draw partition tree **/
    private void recursiveDrawTree(Graphics g, PartitionAddress d2){
        drawCuboid(d2);
        for(int i = 0; i < 8; i++){
            double p[] = d2.getCorners().get(i);
            g.setColor(Color.pink);
            g.setColor(Color.blue);
        }
    }
}
