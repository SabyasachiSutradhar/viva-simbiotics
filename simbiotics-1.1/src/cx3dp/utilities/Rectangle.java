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

package cx3dp.utilities;

import cx3dp.gui.Vector3d;

import java.util.ArrayList;

public class Rectangle
{
	private double [] b;
	private double [] a;
	int projectionDimension;
	public Rectangle(double [] a, double [] b,int projectionDimension)
	{
		this.a = a;
		this.b = b;
		this.projectionDimension = projectionDimension;
	}
	
	public boolean contains(Rectangle rect)
	{
		if(rect.projectionDimension != projectionDimension) return false; //not the same orientation
		if(a[projectionDimension]!=rect.a[projectionDimension]) return false; //not in the same plane
		
		int x = 0;
		int y = 0;
		
		switch(projectionDimension)
		{
			case 0:
				x = 1;
				y = 2;
			break;
			case 1:
				x = 0;
				y = 2;
			break;
			case 2:
				x = 0;
				y = 1;
			break;
		}
		
		
		boolean contained = true; 
		contained &= isbetween(a[x],b[x],rect.a[x]);
		contained &= isbetween(a[x],b[x],rect.b[x]);
		contained &= isbetween(a[y],b[y],rect.a[y]);
		contained &= isbetween(a[y],b[y],rect.b[y]);
		return contained;
	}
	
	
	private boolean isbetween(double a, double b, double c) {
		boolean res = true;
		a = Math.max(a, b);
		b = Math.min(a, b);
		res &= a>=c;
		res &= c>=b;
		return res;
	}

	
	public double getCrossSectionSize()
	{
		double [] temp = Matrix.subtract(a, b);
		double t= 1;
		for(int i=0;i<temp.length;i++)
		{
			if(i!=projectionDimension)
				t*=temp[i];
		}
		return t;
	}

	public ArrayList<Vector3d> edges()
	{
		double [] x,y,z,k;
		if(projectionDimension == 2)
		{
			x = a.clone();
			y = a.clone();
			y[0] = b[0];
			
			z = a.clone();
			z[1] = b[1];
			k = b.clone();
		}
		else if(projectionDimension == 1)
		{
			x = a.clone();
			y = a.clone();
			y[0] = b[0];
			
			z = a.clone();
			z[2] = b[2];
			k = b.clone();
		}
		else
		{
			
				x = a.clone();
				y = a.clone();
				y[1] = b[1];
				
				z = a.clone();
				z[2] = b[2];
				k = b.clone();
		}
		
		
		ArrayList<Vector3d> temp = new ArrayList<Vector3d>();
		temp.add(new Vector3d(x));
		temp.add(new Vector3d(y));
		temp.add(new Vector3d(z));
		temp.add(new Vector3d(k));
		return temp;
	}
	
	public int getProjectionDimension()
	{
		return projectionDimension;
	}
	
	public double [] getCenter()
	{
		return Matrix.scalarMult(0.5,Matrix.add(a, b));
	}

	public void setA(double [] a) {
		this.a = a;
	}

	public double [] getA() {
		return a;
	}

	public void setB(double [] b) {
		this.b = b;
	}

	public double [] getB() {
		return b;
	}

}

