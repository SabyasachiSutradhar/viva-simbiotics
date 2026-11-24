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
import simbiotics.core.objects.PhysicalNode;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.SingleRemotePartitionManager;
import cx3dp.utilities.SomeColors;

import java.awt.Color;
import java.awt.Graphics;

public class RemotePartitionDrawer extends Drawer{


	public RemotePartitionDrawer()
	{
		super();
		SomeColors.initColorField();
		this.drawer_id = "Remote Partitions";
	}
	@Override
	public void draw(Graphics g) {
		Color c = g.getColor();
		
//		
		for (SingleRemotePartitionManager pm : PartitionManagerResolver.I().getRemotePartitions()) {
			
			drawRemoteManager(g,pm);
		}
//		g.setColor(canvas);
	}
	
	private void drawRemoteManager(Graphics g, SingleRemotePartitionManager pm) {
		
		g.setColor(SomeColors.getColorAssociated(pm.getHost().hashCode()));
		drawCuboid(pm.getAddress());
		for (PhysicalNode n : pm.getNodes()) {
			g.setColor(SomeColors.getColorAssociated(pm.getHost().hashCode()));
			drawCircle(new Vector3d(n.getSoNode().getPosition()), 1);
//			g.setColor(Color.blue);
//			drawCircle(old Vector3d(temp.getPosition()), 0.5);
			g.setColor(Color.black);
			drawString(new Vector3d(n.getSoNode().getPosition()), n.getSoNode().getObjectRef().address+": "+n.getSoNode().getObjectRef().partition_id);
//			if(n.getSoNode().getId()==-1661032703999875L)
//			{
//				drawString(old Vector3d(n.soNodePosition()), n.getSoNode().getId()+" _ "+n.getSoNode().getObjectRef().getPartitionId().address);
//			}
		}
	
		
	}
}
