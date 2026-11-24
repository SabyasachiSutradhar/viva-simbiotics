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

public class PartitionNumberDrawer extends Drawer{


	public PartitionNumberDrawer()
	{
		super();
		this.drawer_id = "Partitions numbers";
	}
	@Override
	public void draw(Graphics g) {
//		try
//		{
			synchronized (g) {
				
		
				Color c = g.getColor();
				g.setColor(Color.blue);
				for (PartitionAddress pm : PartitionManagerResolver.I().getLocalPartitionAddresses()) {
				//	recursiveDrawTree(g,pm);
					drawString(new Vector3d(pm.getCenter()),pm.getOctId());
				}
				g.setColor(c);
			}
//		}
//		catch (Exception e) {
//			ShowConsoleOutput.println("cause???");
//			
//		}
	}
	
		

}
