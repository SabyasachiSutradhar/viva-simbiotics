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
import cx3dp.physics.diffusion.AbstractDiffusionNode;
import simbiotics.core.model.World;
import cx3dp.spacialOrganisation.AbstractPartitionManager;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.utilities.Matrix;

import java.awt.Color;
import java.awt.Graphics;
import java.util.ArrayList;

public class GradientDrawer extends Drawer{


	private String chemical;
	private double max=Double.MIN_VALUE;
	private double lastmax;
	public GradientDrawer(String name,String chemical)
	{
		super();
		this.chemical = chemical;
		this.drawer_id = name;
	}

	public GradientDrawer(String chemical)
	{
		super();
		this.chemical = chemical;
		this.drawer_id = "gradient of "+chemical;
	}
	@Override
	public void draw(Graphics g) {
		Color c = g.getColor();
		lastmax = max;
		max=Double.MIN_VALUE;
		g.setColor(c.black);
		for (AbstractPartitionManager pm : PartitionManagerResolver.I().getLocalPartitions()) {
			recursiveDrawTree(g,pm.getDiffusionNode());
		}
		g.setColor(c);

	}

	private void recursiveDrawTree(Graphics g,AbstractDiffusionNode d2) {


		if(!d2.isLeaf())
		{
			for(AbstractDiffusionNode d:d2.getLocalSubnodes())
			{
				recursiveDrawTree(g, d);
			}
		}
		else
		{

			//				if(!d2.getSubstances().containsKey(chemical)) return;

			//double localcon = d2.getConcentration(chemical, d2.getCenter());
			//max = Maths.max(localcon, max);

			// get 3 random positions and calculate the differences	
			//				for (int i =0;i<10;i++) {
			//					for (int j =0;j<10;j++) {
			//					
			//
			//					
			//						g.setColor(col);
			//						drawCircle(old Vector3d(randpos),len/(10));
			//						g.setColor(Color.black);
			////						drawString(old Vector3d(randpos),""+concentration);
			//					}
			
//			g.setColor(Color.red);
//			double max=0,min=Double.MAX_VALUE;
//			double [] max_dir=d2.getCenter();
//			for(double []a:genDescretePoints())
//			{
//				double[] pos = Matrix.add(d2.getCenter(),a);
//				double temp =d2.getConcentration(chemical, pos);
//				if(max<temp)
//				{
//					max = temp;
//					max_dir=pos;
//				}
//				min = Maths.min(min,d2.getConcentration(chemical, pos));
//			}
//			
//			
//			for(double []a:genDescretePoints())
//			{
//				double[] pos = Matrix.add(d2.getCenter(),a);
//				Color canvas = Param.X_LIGHT_RED;
//				g.setColor(canvas);
//				drawCircle(old Vector3d(pos), 40);
//				double temp =d2.getConcentration(chemical, pos);
//				g.setColor(canvas.black);
//				drawString(old Vector3d(pos), ""+temp);
//			}
//			double[] dir = Matrix.scalarMult(100,Matrix.normalize());
			//	Vector3d start = old Vector3d(Matrix.add(dir,d2.getCenter()));
			double [] max_dir = d2.getGradient(this.chemical,d2.getAddress().getCenter()); 
			max_dir = Matrix.add(max_dir,d2.getAddress().getCenter());
			g.setColor(Color.black);
			drawLine(new Vector3d( max_dir), new Vector3d(d2.getAddress().getCenter()));
			g.setColor(Color.pink);
			drawCircle(new Vector3d(max_dir), 3);
			
		}


//		double localcon =d2.getConcentration(chemical, d2.getCenter());
//
//		double[][] vectorsToNeighbors = old double[3][];
//		double[] differencesBetweenTheNeighborsAndThis = old double[3];

		// get 3 random positions and calculate the differences	
		//				for (int i =0;i<3;i++) {
		//					
		//					double[] pos = Matrix.add(d2.getCenter(),Matrix.randomNoise(0.4, 3));
		//					
		//				
		//					double cur_con = d2.getConcentration(chemical, pos);
		//					
		//					// prepare the linear system to be solved
		//					vectorsToNeighbors[i] = Matrix.subtract(d2.getCenter(), pos);
		//					differencesBetweenTheNeighborsAndThis[i] = (cur_con-localcon);
		//					// only three equations;
		//				}


		



	}
	private Color getRightColor(Color col,double t, double max,double min) {
		int alpha = Math.min(255,(int)(255.0/(max-min)*(t-min)));
		return new Color(col.getRed(),col.getGreen(),col.getBlue(),alpha);
	}

	private double [] getRandom(int i, int j,double space)
	{
		double [] tmp =Matrix.randomNoise(200, 2);
		double [] temp2 = new double [3];
		temp2[0] = i*space;
		temp2[1] = j*space;
		temp2[2] = 0;
		return temp2;
	}

	private ArrayList<double []> genRandompoints()
	{
		double r=200;
		ArrayList<double[]> temp = new ArrayList<double[]>();
		for(int i=0;i<10;i++)
		{
			double phi = World.getRandomDouble()*Math.PI*2;
			for(int j=0;j<10;j++)
			{
				double theta = World.getRandomDouble()*Math.PI*2-Math.PI;
				double [] t = new double[3];
				t[0]=r*Math.cos(theta)*Math.cos(phi);
				t[1]=r*Math.cos(theta)*Math.sin(phi);
				t[2]=r*Math.sin(theta);
				temp.add(t);
			}
		}
		return temp;
	}
	
	private ArrayList<double []> genDescretePoints()
	{
		double r=200;
		ArrayList<double[]> temp = new ArrayList<double[]>();
		
		for(double phi=0;phi<2*Math.PI;phi+=Math.PI/8)
		{
			for(double theta=Math.PI-Math.PI/8;theta<Math.PI;theta+=Math.PI/8)
			{
				double [] t = new double[3];
				t[0]=r*Math.cos(theta)*Math.cos(phi);
				t[1]=r*Math.cos(theta)*Math.sin(phi);
				t[2]=r*Math.sin(theta);
				temp.add(t);
			}
		}
		return temp;
	}

}
