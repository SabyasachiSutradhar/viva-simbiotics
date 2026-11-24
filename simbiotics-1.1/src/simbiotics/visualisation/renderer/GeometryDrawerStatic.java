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
import simbiotics.library.models._ding.ImageRenderer;
import simbiotics.utils.maths.Maths;
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.plugs.interfaces.iEncoding;

import java.awt.*;
import java.util.HashMap;
import java.util.Map;


public class GeometryDrawerStatic extends Drawer {
	public ImageRenderer renderer;
	private String species_id;

	/** Constructor **/
	public GeometryDrawerStatic(){
		super();
		this.drawer_id = species_id;
	}
	public GeometryDrawerStatic(ImageRenderer renderer){
		super();
		this.drawer_id = species_id;
		this.renderer = renderer;
	}


	/** Draw all the cells of the defined type **/
	public void draw(Graphics g){
		Color c = g.getColor();
		try{

			if(renderer == null){
				HashMap<Integer, Pair<CellEncoding, CellEncoding>> capsules = PopulationGeometryRenderer.capsules;

				for(Map.Entry<Integer, Pair<CellEncoding, CellEncoding>> cell : capsules.entrySet()){
					CellEncoding p1 = cell.getValue().getKey();
					CellEncoding p2 = cell.getValue().getValue();

					drawCapsular(g, p1, p2);
				}
			}else{
				HashMap<Integer, Pair<CellEncoding, CellEncoding>> capsules = renderer.capsules;

				for(Map.Entry<Integer, Pair<CellEncoding, CellEncoding>> cell : capsules.entrySet()){
					CellEncoding p1 = cell.getValue().getKey();
					CellEncoding p2 = cell.getValue().getValue();

					drawCapsular(g, p1, p2);
				}

				for(iEncoding encoding : renderer.population_encoding.getInstances().values())
					drawSphere(g, (double[])encoding.getData("position"), (double)encoding.getData("radius"), (Color)encoding.getData("colour"));
			}
		}catch(Exception e){
			System.out.println("BacteriaDrawer: error!");
		}
		g.setColor(c);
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

	public void drawSphere(Graphics g, double[] position, double radius, Color color){
		g.setColor(color);
		drawCircle(new Vector3d(position), radius);
	}

	/** Getters and setters **/
	public String getSpeciesId() {
		return species_id;
	}
	public void setSpeciesId(String bacteriaType) {
		this.species_id = bacteriaType;
	}
}
