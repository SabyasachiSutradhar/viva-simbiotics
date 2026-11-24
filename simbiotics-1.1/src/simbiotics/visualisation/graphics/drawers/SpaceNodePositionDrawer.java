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

import simbiotics.visualisation.graphics.render.GUIFrame;
import cx3dp.gui.Vector3d;
import cx3dp.gui.simulation.OutD;
import cx3dp.spacialOrganisation.Iterator;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.PartitionManager;

import java.awt.Color;
import java.awt.Graphics;

public class SpaceNodePositionDrawer extends Drawer{


	public SpaceNodePositionDrawer()
	{
		super();
		this.drawer_id = "Position drawer";
	}
	
	@Override
	public void draw(Graphics g) {
		long currentmarked = Long.MAX_VALUE;
		try{
			String text = GUIFrame.getCurrent().getMarking().getText();
			currentmarked= Long.parseLong(text);
		}
		catch (Exception e) {
			
		}
		try{
			Color c = g.getColor();
			g.setColor(Color.red);
			for (PartitionManager p : PartitionManagerResolver.I().getLocalPartitions()) {
//				if(p.address.address != 12) 
//					continue;
				if(p.count() ==0) continue;
				Iterator iter = p.getIterator();
				iter.next();
				while(!iter.isAtEnd())
				{
					
					g.setColor(Color.black);
					double[] ps = iter.getCurrent().getPosition();
					drawString(new Vector3d(ps),String.format("%.2f%n", ps[0]) +","
							+String.format("%.2f%n", ps[1])+","+
							String.format("%.2f%n", ps[2]));
					iter.next();
					
					
				}
			}
			g.setColor(c);
		}
		catch(Exception e){
			OutD.println("an error has occured during draw");
		}
		
		
	}
	
	
}
