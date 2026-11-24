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
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.PartitionAddress;

import java.awt.Color;
import java.awt.Graphics;

public class PartitionNeighbourDrawer extends Drawer{


	public PartitionNeighbourDrawer()
	{
		super();
		this.drawer_id = "Partition neighbours";
	}
	@Override
	public void draw(Graphics g) {
//		try
//		{
			synchronized (g) {
				
		
				Color c = g.getColor();
				g.setColor(Color.black);
				for (PartitionAddress pm : PartitionManagerResolver.I().getLocalPartitionAddresses()) {
					recursiveDrawTree(g,pm);
				//	drawString(old Vector3d(pm.getCenter()),pm.address+"");
				}
				g.setColor(c);
			}
//		}
//		catch (Exception e) {
//			ShowConsoleOutput.println("cause???");
//			
//		}
	}
	
		
	
	
	private void recursiveDrawTree(Graphics g,PartitionAddress d2) {
			for(PartitionAddress p:  d2.getNeighbours())
			{
				this.drawLine(new Vector3d(p.getCenter()),new Vector3d(d2.getCenter()));
			}
		
	}
}
