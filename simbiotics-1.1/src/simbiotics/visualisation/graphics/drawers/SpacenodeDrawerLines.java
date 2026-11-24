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
import cx3dp.gui.simulation.OutD;
import cx3dp.spacialOrganisation.Iterator;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.PartitionManager;

import java.awt.Color;
import java.awt.Graphics;

public class SpacenodeDrawerLines extends Drawer{


	public SpacenodeDrawerLines()
	{
		super();
		this.drawer_id = "Spacenodes order";
	}
	
	@Override
	public void draw(Graphics g) {
		try{
			Color c = g.getColor();
			g.setColor(Color.red);
			for (PartitionManager p : PartitionManagerResolver.I().getLocalPartitions()) {
				Iterator iter = p.getIterator();
				iter.next();
				if(!iter.isAtEnd())
				{
					
					g.setColor(Color.green);
					drawCircle(new Vector3d(iter.getCurrent().getPosition()), 0.1);
					g.setColor(Color.red);
					Vector3d start = new Vector3d(iter.getCurrent().getPosition());
					Vector3d end;
					while(!iter.isAtEnd())
					{
						end =  new Vector3d(iter.getCurrent().getPosition());
						drawLine(start,end);
						iter.next();
						start = end;
					}
				}	
			}
			g.setColor(c);
		}
		catch(Exception e){
			OutD.println("an error has occured during draw");
		}
		
		
	}
	
	
}
