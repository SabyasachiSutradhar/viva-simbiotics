/*
Copyright (C) 2009 Frédéric Zubler, Rodney J. Douglas,
Dennis Göhlsdorf, Toby Weston, Andreas Hauri, Roman Bauer,
Sabina Pfister & Adrian M. Whatley.

This file is part of CX3D.

CX3D is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

CX3D is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with CX3D.  If not, see <http://www.gnu.org/licenses/>.
*/

package cx3dp.gui.spacialOrganisation;

import simbiotics.visualisation.graphics.drawers.Drawer;
import cx3dp.gui.simulation.OutD;
import cx3dp.spacialOrganisation.PartitionManager;
import cx3dp.gui.Vector3d;
import simbiotics.core.objects.PhysicalNode;
import cx3dp.spacialOrganisation.Iterator;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.utilities.SomeColors;

import java.awt.Color;
import java.awt.Graphics;

public class DrawNodesToExchange extends Drawer{


	public DrawNodesToExchange()
	{
		super();
		SomeColors.initColorField();
		this.drawer_id = "Exchange nodes";
	}
	@Override
	public void draw(Graphics g) {
		Color c = g.getColor();
		try{
			g.setColor(Color.red);
			for (PartitionManager p : PartitionManagerResolver.I().getLocalPartitions()) {
				Iterator iter = p.getIterator();
				iter.next();
				
				while(!iter.isAtEnd())
				{
					PhysicalNode pn = p.getPhysicalNode(iter.getCurrent());
					int i = 0;
					for (String host : pn.depending_hosts) {
						i++;
						g.setColor(Color.black);
						if(pn.getSoNode().getID()==-1661032703999875L)
						{
							drawString(new Vector3d(pn.getSoNodePosition()), pn.getSoNode().getID()+"");
						}
						drawCircle(new Vector3d(iter.getCurrent().getPosition()), 4, i * 2);
						g.setColor(SomeColors.getColorAssociated(host.hashCode()+1));
						drawCircle(new Vector3d(iter.getCurrent().getPosition()), 2, i * 2);
						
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

}
