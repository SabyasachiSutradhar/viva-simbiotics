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

package simbiotics.visualisation.renderer;

import cx3dp.gui.Vector3d;
import cx3dp.utilities.Matrix;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.utils.maths.Maths;
import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.utils.tools.model_encoding.PopulationEncoding;
import simbiotics.plugs.interfaces.iEncoding;

import java.awt.*;


public class GeometryDrawerStaticAnimated extends Drawer {
	public AnimationRenderer renderer;

	/** Constructor **/
	public GeometryDrawerStaticAnimated(){
		super();
		this.drawer_id = "Render geometries";
	}
	public GeometryDrawerStaticAnimated(AnimationRenderer renderer){
		super();
		this.drawer_id = "Render geometries";
		this.renderer = renderer;
	}


	/** Draw all the cells of the defined type **/
	public void draw(Graphics g){
		Color c = g.getColor();
		try{
			PopulationEncoding encoding  = renderer.getCurrentEncoding();
			for(iEncoding cell : encoding.getInstances().values()){
				if(cell.getData("body_type").equals("singular"))
					drawSphere(g, cell);
				else
					drawCapsule(g, cell);
			}
		}catch(Exception e){
			e.printStackTrace();
			System.out.println("BacteriaDrawer: error!");
		}
		g.setColor(c);
	}

	public void drawSphere(Graphics g, iEncoding encoding){
		iEncoding cell = encoding.getData("cell");
		Color color = cell.getData("colour");
		double[] position = cell.getData("position");

		g.setColor(color);
		double radius = cell.getData("radius");

		drawCircle(new Vector3d(position), radius);

	}

	public void drawCapsule(Graphics g, iEncoding encoding){
		CellEncoding part1 = encoding.getData("part1");
		CellEncoding part2 = encoding.getData("part2");
		drawCapsular(g, part1, part2);
	}

	public void drawCapsular(Graphics g, CellEncoding p1, CellEncoding p2){
		double radius = p1.getData("radius");
		double[] point_a = p1.getData("position");
		double[] point_b = p2.getData("position");

		double[] line = Matrix.subtract(point_b, point_a);
		double[] orientation = Matrix.normalize(line);

		double[] point_a_line = Matrix.add(point_a, Matrix.scalarMult(radius, orientation));
		double[] point_b_line = Matrix.subtract(point_b, Matrix.scalarMult(radius, orientation));

		g.setColor((Color)p1.getData("colour"));
		drawCircle(new Vector3d(point_a), radius);
		drawCircle(new Vector3d(point_b), radius);
		if(Maths.areEquivalent(line, World.getInstance().getShortestVectorBetween(point_b, point_a)))
			drawLine(new Vector3d(point_a_line), new Vector3d(point_b_line), (int) (radius * 2));
	}
}
