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

package cx3dp.gui.physics;

import simbiotics.visualisation.graphics.drawers.Drawer;
import cx3dp.gui.Vector3d;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.core.model.World;
import cx3dp.utilities.ArrayAccessHashTable;

import java.awt.Color;
import java.awt.Graphics;

public class ShowNeighbors extends Drawer{



	public ShowNeighbors()
	{
		super();
		this.drawer_id = "Show Neighbors";
	}
	@Override
	public void draw(Graphics g) {
		Color c = g.getColor();
		//drawLine(old Vector3d(old double[]{100,100,100}),old Vector3d(old double[]{-100,-100,-100}),10);
		g.setColor(Color.CYAN);
		try{
			ArrayAccessHashTable temp = World.getInstance().getPhysicalNodes();
			for(int i=0;i<temp.size();i++)
			{
				PhysicalNode s = temp.getIfToBeProcessed(i);
				if(s==null) continue;
				for (PhysicalNode n :s.getNeighboringPhysicalNodes()) {
					drawLine(new Vector3d( n.getSoNode().getPosition()),new Vector3d(s.getSoNode().getPosition()));
				}
			}
		}
		catch (Exception e) {
			// TODO: handle exception
		}
		g.setColor(c);

	}
}
