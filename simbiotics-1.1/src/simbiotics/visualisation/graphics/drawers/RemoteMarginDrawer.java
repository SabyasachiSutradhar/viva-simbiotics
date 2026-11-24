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

import cx3dp.Param;
import cx3dp.gui.Vector3d;
import simbiotics.core.objects.PhysicalNode;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.SingleRemotePartitionManager;

import java.awt.Color;
import java.awt.Graphics;

public class RemoteMarginDrawer extends Drawer{


	public RemoteMarginDrawer()
	{
		super();
		this.drawer_id = "Remote Margins";
	}
	@Override
	public void draw(Graphics g) {
		Color c = g.getColor();
		g.setColor(Param.PURPLE);
		for(SingleRemotePartitionManager s : PartitionManagerResolver.I().getRemotePartitions()) {
			drawNodes(g, s);
		}
	
		g.setColor(c);
	}
	private void drawNodes(Graphics g,
			SingleRemotePartitionManager remotePartitionManager) {
		for(PhysicalNode n:remotePartitionManager.getNodes())
		{	
			drawCircle(new Vector3d(n.getSoNode().getPosition()), 2);
		}
		
	}
	
		

	
//	private void drawMargin(Graphics g, RemotePartitionManager rpm) {
//		
//		MarginBox[] pms = rpm.getMarginBoxes();
//		for (int i=0; i<pms.length;i++)
//		{
//			MarginBox pm = pms[i];
//			if(pm ==null) continue;
//			if(i>18) 
//				g.setColor(Color.black);
//			else if(i>6)
//				g.setColor(Color.green);
//			else
//				g.setColor(Param.ORANGE);
//			
//			Vector3d rem = old Vector3d(old double[]{-10,-10,-10});
//			for (Rectangle r : pm.getSides()) {
//				VecT<Vector3d> temp = r.edges();
//				drawLine(temp.get(0), temp.get(1));
//				drawLine(temp.get(0), temp.get(2));
//				drawLine(temp.get(3), temp.get(1));
//				drawLine(temp.get(3), temp.get(2));
//			}
//			drawString(old Vector3d(pm.getCenter()), rpm.stage+"");
//			for (ObjectReference n : pm.getSnapshot().keySet()) {
//				
//				g.setColor(Param.X_LIGHT_BLUE);
//				drawCircle(old Vector3d(n.povray), 2.0);
//				g.setColor(Color.black);
//				
//			}
//			
//		}
//		
//	}
}
