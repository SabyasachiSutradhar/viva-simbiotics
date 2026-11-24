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
import cx3dp.spacialOrganisation.ObjectReference;
import cx3dp.spacialOrganisation.PartitionManager;

import java.awt.Color;
import java.awt.Graphics;



public class SpacenodeCornerDrawer extends Drawer{


	public SpacenodeCornerDrawer()
	{
		super();
		this.drawer_id = "Spacenode Corners";
	}
	
	@Override
	public void draw(Graphics g) {
		try{
			Color c = g.getColor();
			g.setColor(Color.black);
			for (PartitionManager p : PartitionManagerResolver.I().getLocalPartitions()) {
				Iterator iter = p.getIterator();
				iter.next();
				while(!iter.isAtEnd())
				{
					for (double[] i: getCorners(iter.getCurrent(), 10)) {
						drawCircle(new Vector3d(i), 1);
					}
					iter.next();
				}
			}
			g.setColor(c);
		}
		catch(Exception e){
			OutD.println("an error has occured during draw");
		}
		
		
	}
	
	public double [][] getCorners(ObjectReference middle,double radius)
	{

		double [][] corners= new double [8][];
		double [] corner000;
		double [] corner001;
		double [] corner010;
		double [] corner011;
		double [] corner100;
		double [] corner101;
		double [] corner110;
		double [] corner111;
		
		double [] coordinats = middle.getPosition();
		corner000= coordinats.clone();
		corner000[0] -=radius;corner000[1] -=radius;corner000[2] -=radius;
		corners[0] = corner000;
		
		corner001= coordinats.clone();
		corner001[0] -=radius;corner001[1] -=radius;corner001[2] +=radius;
		corners[1] = corner001;
		
		corner010= coordinats.clone();
		corner010[0] -=radius;corner010[1] +=radius;corner010[2] -=radius;
		corners[2] = corner010;
		
		corner011= coordinats.clone();
		corner011[0] -=radius;corner011[1] +=radius;corner011[2] +=radius;
		corners[3] = corner011;
		
		corner100= coordinats.clone();
		corner100[0] +=radius;corner100[1] -=radius;corner100[2] -=radius;
		corners[4] = corner100;
		
		corner101= coordinats.clone();
		corner101[0] +=radius;corner101[1] -=radius;corner101[2] +=radius;
		corners[5] = corner101;
		
		corner110= coordinats.clone();
		corner110[0] +=radius;corner110[1] +=radius;corner110[2] -=radius;
		corners[6] = corner110;
		
		corner111= coordinats.clone();
		corner111[0] +=radius;corner111[1] +=radius;corner111[2] +=radius;
		corners[7] = corner111;
		return corners;
	}
}
