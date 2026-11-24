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
import cx3dp.gui.Vector3d;

import java.awt.Color;
import java.awt.Graphics;

public class OutCastPositionDrawer extends Drawer{

	public static double [] outcast =null;
	public OutCastPositionDrawer()
	{
		super();
		this.drawer_id = "Outcast Position";
	}
	
	@Override
	public void draw(Graphics g) {
		Color c = g.getColor();
		
		g.setColor(Color.green);
		if(outcast!=null)
		{
			drawCircle(new Vector3d(outcast), 3);
		}
		g.setColor(c);
	}
	
}
