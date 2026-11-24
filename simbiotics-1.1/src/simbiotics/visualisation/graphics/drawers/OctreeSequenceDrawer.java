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
import cx3dp.physics.diffusion.DiffusionNodeManager;
import cx3dp.utilities.Rectangle;

import java.awt.Color;
import java.awt.Graphics;
import java.util.ArrayList;

public class OctreeSequenceDrawer extends Drawer{


	public OctreeSequenceDrawer()
	{
		super();
	this.drawer_id = "octree sequence drawer";
	}
	@Override
	public void draw(Graphics g) {
		g.setColor(Color.orange);
		for (AbstractDiffusionNode n : DiffusionNodeManager.getInstance().getLocalDiffusionNodes()) {
			Drawsingle(g, n);
		}
	}
	
	private void Drawsingle(Graphics g,AbstractDiffusionNode d2) {
			for (Rectangle r : d2.getAddress().getSides()) {
				ArrayList<Vector3d> temp = r.edges();
				drawLine(temp.get(0), temp.get(1));
				drawLine(temp.get(0), temp.get(2));
				drawLine(temp.get(3), temp.get(1));
				drawLine(temp.get(3), temp.get(2));
			}
//			drawString(old Vector3d(d2.getMiddle()),d2.address.id+"");
	}
}
