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

package cx3dp.gui.biology;

import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.plugs.base.Geometry;
import cx3dp.gui.simulation.OutD;
import cx3dp.gui.Vector3d;

import java.awt.Graphics;
import java.util.Vector;

import simbiotics.library.agents.Cell;

public class GolgiStaining extends Drawer{


	public static Vector<Cell> cells = new Vector<Cell>();
	
	
	public GolgiStaining()
	{
		super();
		this.drawer_id = "golgi staining";
	}
	@Override
	public void draw(Graphics g) {

		try{
			for (Cell c: cells) {
				g.setColor(c.getBody().getColor());
				visit(c.getGeometry());
			
			}
		}
		catch (Exception e) {
			OutD.println(e);
		}

	}
	private void visit(Geometry geometry) {
		drawCircle(new Vector3d(geometry.mass_location), geometry.getDiameter() / 2);
		
	}
	
	
	
}
