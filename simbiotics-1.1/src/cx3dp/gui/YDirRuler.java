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

package cx3dp.gui;

import simbiotics.visualisation.graphics.drawers.Drawer;

import java.awt.Color;
import java.awt.Graphics;

public class YDirRuler extends Drawer {


	public YDirRuler()
	{
		super();
	 	this.drawer_id = "Y Ruler";
	}

	@Override
	public void draw(Graphics g) {
		Color c = g.getColor();
		g.setColor(c.black);
		int length = 200;
		for(int i=0;i<length;i+=length/20)
		{
			drawLine(new Vector3d(0, i, 0), new Vector3d(10, i, 0));
			drawString(new Vector3d(12, i-4, 0), i+" um");
		}
		drawLine(new Vector3d(0, 0, 0), new Vector3d(0, length, 0));
		
		g.setColor(c);

	}

}
