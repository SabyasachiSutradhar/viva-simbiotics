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
import cx3dp.utilities.Rectangle;
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import simbiotics.utils.maths.Maths;

import java.awt.*;
import java.util.ArrayList;

public class OctreeNeighbourDrawer extends Drawer {

    double[] position;

    public OctreeNeighbourDrawer(double[] position){
        super();
        this.position = position;
        this.drawer_id = "octree neighbour drawer";
    }

    int n = 0;
    public void draw(Graphics graphics){
        n = 0;
        graphics.setColor(ColourSchemeManager.octree_colour);
        for(AbstractPartitionManager p_manager : PartitionManagerResolver.I().getLocalPartitions())
            recursiveDrawTree(graphics, p_manager.getDiffusionNode());
    }

    private void recursiveDrawTree(Graphics graphics, AbstractDiffusionNode diffusion_node){
        if(Maths.areEquivalent(diffusion_node.getAddress().getCenter(), position)){
        for(Rectangle rectangle : diffusion_node.getAddress().getSides()){
                ArrayList<Vector3d> edges = rectangle.edges();
                drawLine(edges.get(0), edges.get(1));
                drawLine(edges.get(0), edges.get(2));
                drawLine(edges.get(3), edges.get(1));
                drawLine(edges.get(3), edges.get(2));

                for(AbstractDiffusionNode neighbour : diffusion_node.getNeighbourNodes()){
                    for(Rectangle rectangle2 : neighbour.getAddress().getSides()){
                        ArrayList<Vector3d> edges2 = rectangle2.edges();
                        drawLine(edges2.get(0), edges2.get(1));
                        drawLine(edges2.get(0), edges2.get(2));
                        drawLine(edges2.get(3), edges2.get(1));
                        drawLine(edges2.get(3), edges2.get(2));
                    }
                }
            }
        }

        if(!diffusion_node.isLeaf())
            for(AbstractDiffusionNode d : diffusion_node.getLocalSubnodes())
                recursiveDrawTree(graphics, d);
        else{
            //drawString(old Vector3d(diffusion_node.getAddress().getCenter()),diffusion_node.getAddress().getOctId());
        }
    }
}
