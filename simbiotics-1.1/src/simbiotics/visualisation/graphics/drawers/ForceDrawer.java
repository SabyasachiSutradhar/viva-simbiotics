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
import simbiotics.core.objects.PhysicalNode;
import simbiotics.plugs.base.Geometry;
import cx3dp.spacialOrganisation.*;
import cx3dp.spacialOrganisation.PartitionManagerResolver;

import java.awt.Color;
import java.awt.Graphics;



public class ForceDrawer extends Drawer{



	public ForceDrawer()
	{
		super();
		this.drawer_id = "Force";
	}
//	@Override
//	public void draw(Graphics g) {
//		Color canvas = g.getColor();
//
//		Set<Long> temp = World.getInstance().physicalSphereList.keySet();
//		for(long i:temp)
//		{
//			try
//			{
//				Sphere s = World.getInstance().physicalSphereList.get(i);
//				g.setColor(s.getColor());
//				drawCircle( old Vector3d(s.getSomaElement().getGeometry().getSoNode().getPosition()), s.getDiameter());
//			}
//			catch (Exception e) {
//				// TODO: handle exception
//			}	
//		}
//		g.setColor(canvas);
//	}
	
	public void draw(Graphics g) {

		try{
			Color c = g.getColor();
			g.setColor(Color.red);
			for (PartitionManager p : PartitionManagerResolver.I().getLocalPartitions()) {
				Iterator iter = p.getIterator();
				iter.next();
				while(!iter.isAtEnd())
				{
				
						ObjectReference r = iter.getCurrent();
						AbstractPartitionManager pm = PartitionManagerResolver.I().resolve(r.getPartitionId());
						PhysicalNode o = pm.getPhysicalNode(r);
						Geometry po = (Geometry)o;
						drawArrow(g,new Vector3d(po.getSoNode().getPosition()),new Vector3d(po.getLastForce()));
						iter.next();
					
				}
			}
			g.setColor(c);
		}
		catch(Exception e){
			OutD.println("an error has occured during draw"+e);
		}
	}
}
