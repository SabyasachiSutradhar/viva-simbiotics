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
import cx3dp.utilities.Cuboid;
import cx3dp.utilities.Rectangle;
import simbiotics.visualisation.graphics.render.ColourSchemeManager;

import java.awt.*;
import java.util.ArrayList;

public class VoxelDrawer extends Drawer {


    public ArrayList<Cuboid> voxels;

    public VoxelDrawer(){
        super();
        this.drawer_id = "voxel drawer";
        voxels = new ArrayList<>();
    }

    public void addVoxel(Cuboid voxel){
        voxels.add(voxel);
    }

    @Override
    public void draw(Graphics graphics){
        graphics.setColor(ColourSchemeManager.octree_colour);
        for(Cuboid voxel : voxels)
            recursiveDrawTree(voxel);
    }

    private void recursiveDrawTree(Cuboid voxel){
        for(Rectangle rectangle : voxel.getSides()){
            ArrayList<Vector3d> edges = rectangle.edges();
            drawLine(edges.get(0), edges.get(1));
            drawLine(edges.get(0), edges.get(2));
            drawLine(edges.get(3), edges.get(1));
            drawLine(edges.get(3), edges.get(2));
        }
    }
}
