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

import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.visualisation.graphics.drawers.Drawer;
import cx3dp.gui.Vector3d;
import simbiotics.core.model.World;

import java.awt.Color;
import java.awt.Graphics;
import java.util.ArrayList;
import java.util.Collection;

public class CellModuleDrawer extends Drawer{

	

	public CellModuleDrawer()
	{
		super();
		this.drawer_id = "Cell iBehaviour";
	}
	@Override
	public void draw(Graphics g) {
		Color c = g.getColor();
		//drawLine(old Vector3d(old double[]{100,100,100}),old Vector3d(old double[]{-100,-100,-100}),10);
		
		try{
			Collection<iAgent> temp =  World.getInstance().getCellList();
			for(iAgent s : temp){
				ArrayList<iBehaviour> cellModules = new ArrayList<>(s.getCellModules());
				for(iBehaviour cm: cellModules){
					g.setColor(Color.pink);
					Vector3d origin = new Vector3d(s.getPosition());
					drawCircle(origin, 2);
					g.setColor(Color.black);
					drawString(origin, cm.toString());
				}
				

				
			}
		}
		catch (Exception e) {
			// TODO: handle exception
		}
		g.setColor(c);
		
	}
}
