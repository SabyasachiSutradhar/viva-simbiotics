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

import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.visualisation.graphics.drawers.Drawer;
import cx3dp.utilities.Cuboid;
import cx3dp.utilities.Line;

import java.awt.Color;
import java.awt.Graphics;
import java.util.ArrayList;

public class RoiDrawer extends Drawer {


	public RoiDrawer() {
		super();
		this.drawer_id = "Roid Drawer";
	}

	@Override
	public void draw(Graphics g) {
		g.setColor(Color.GREEN);
	
		Cuboid c = GUIFrame.getCurrent().canvas.getRoi();
		
		ArrayList<Line> temp = c.getLines();

		for(Line l:temp) drawLine(new  Vector3d(l.getA()), new  Vector3d(l.getB()));
	}
}
