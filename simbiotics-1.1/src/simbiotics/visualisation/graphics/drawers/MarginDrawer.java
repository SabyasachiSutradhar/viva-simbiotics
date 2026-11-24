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

import cx3dp.spacialOrganisation.AbstractPartitionManager;
import cx3dp.spacialOrganisation.PartitionManagerResolver;

import java.awt.Color;
import java.awt.Graphics;

public class MarginDrawer extends Drawer{


	public MarginDrawer()
	{
		super();
		this.drawer_id = "Margins";
	}
	@Override
	public void draw(Graphics g) {
		Color c = g.getColor();
		g.setColor(Color.lightGray);
		for (AbstractPartitionManager pm : PartitionManagerResolver.I().getLocalPartitions()) {
//			drawMargin(g,((PartitionManager)pm).getMarginBoxes());
		}
		g.setColor(c);
	}
	
		

//	
//	private void drawMargin(Graphics g, MarginBox[] pms) {
//		if(pms==null) return;
//		for (MarginBox pm : pms) {
//			if(pm ==null) continue;
//			Vector3d rem = old Vector3d(old double[]{-10,-10,-10});
//			for (Rectangle r : pm.getSides()) {
//				VecT<Vector3d> temp = r.edges();
//				drawLine(temp.get(0), temp.get(1));
//				drawLine(temp.get(0), temp.get(2));
//				drawLine(temp.get(3), temp.get(1));
//				drawLine(temp.get(3), temp.get(2));
//			}
//			g.setColor(Color.blue);
//			for (ObjectReference n : pm.getSnapshot().keySet()) {
//				
//				drawCircle(old Vector3d(n.povray), 2.0);
//			}
//			g.setColor(Color.lightGray);
//		}
//		
//	}
}
