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
import cx3dp.utilities.Matrix;

import java.awt.Color;
import java.awt.Graphics;
import java.util.ArrayList;

public class sphere extends Drawer {


	public sphere()
	{
		super();
		this.drawer_id = "X dir";
	}

	@Override
	public void draw(Graphics g) {
		Color c = g.getColor();
		g.setColor(c.black);
		double r = 2;
		ArrayList<Vector3d> temp = SpherePointsWithBorder(200,10,r);
		for (Vector3d i :temp) {
			drawCircle(i, r);
			
		}
		g.setColor(c.red);
		for (Vector3d i1 :temp) {
			for (Vector3d i :getNeighbour(temp,i1, 4)) {
				drawLine(i1, i);
				
			}
		}
		
		g.setColor(c);

	}

	public ArrayList<Vector3d> SpherePoints(int n)
	{
		int i;
		double x, y, z, w, t;
		double r= 30;
		ArrayList<Vector3d> temp = new ArrayList<Vector3d>();
		for( i=0; i< n; i++ ) {
			z = r*(2.0 * Matrix.getRandomDouble() - 1.0);
			t =  2.0 * Math.PI * Matrix.getRandomDouble();
			w =  Math.sqrt( r - z*z );
			x = w * Math.cos( t );
			y = w * Math.sin( t );
			temp.add(new Vector3d(x,y,z));
		}
		return temp;
	}
	
	
	public ArrayList<Vector3d> SpherePointsWithBorder(int n,double r,double r2)
	{
		int i;
		double x, y, z, w, t;
		ArrayList<Vector3d> temp = new ArrayList<Vector3d>();
		
		while(temp.size()<n) {
			z = r*(2.0 * Matrix.getRandomDouble() - 1.0);
			t =  2.0 * Math.PI * Matrix.getRandomDouble();
			w =  Math.sqrt( r*r - z*z );
			x = w * Math.cos( t );
			y = w * Math.sin( t );
			Vector3d newV = new Vector3d(x,y,z);
			boolean toadd = true;
			for (Vector3d v : temp) {
				if(v.disance(newV)<r2)
				{
					toadd = false;
				}
			}
			if(toadd)
			{
				temp.add(newV);
			}
		}
		return temp;
	}

	public ArrayList<Vector3d> getNeighbour(ArrayList<Vector3d> all,Vector3d middle,double r)
	{
		ArrayList<Vector3d> temp = new ArrayList<Vector3d>();
		for(Vector3d v: all)
		{
			if(v.disance(middle)<r)
			{
				temp.add(v);
			}
		}
		return temp;
	}

}
