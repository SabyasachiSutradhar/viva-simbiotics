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
import cx3dp.utilities.Matrix;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.interfaces.iBody;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.library.morphologies.BranchingBody;
import simbiotics.library.morphologies.CapsularBody;
import simbiotics.library.morphologies.ChainedBody;
import simbiotics.library.geometry.Sphere;
import simbiotics.utils.maths.Maths;

import java.awt.*;
import java.util.ArrayList;


public class BacteriaPressureDrawer extends Drawer {
	public String species_id = "";
	public int factor = 1;

	/** Constructor **/
	public BacteriaPressureDrawer(){
		super("pressure");
	}
	public BacteriaPressureDrawer(String species_id, int factor){
		this();
		this.drawer_id = species_id;
		this.species_id = species_id;
		this.factor = factor;
		this.drawer_id = "pressure";
	}

	/** Draw all the cells of the defined type **/
	public void draw(Graphics g){
		Color c = g.getColor();
		ArrayList<iAgent> cells = World.getInstance().getCellList();

		for(int i = 0; i < cells.size(); i++){
			iAgent cell = cells.get(i);

			if(cell == null)
				continue;
			if(!cell.getAgentType().equals(species_id))
				continue;

			drawCell(g, cell);
		}
		g.setColor(c);
	}

	/** Draw an individual cell **/
	public void drawCell(Graphics g, iAgent c){
		ArrayList<Geometry> geometries = c.getFullBody();

		if(c.getBody() instanceof CapsularBody){
			drawCapsular(g, (CapsularBody) c.getBody());
			return;
		}
		if(c.getBody() instanceof ChainedBody){
			drawChain(g, (ChainedBody) c.getBody());
			return;
		}
		if(c.getBody() instanceof BranchingBody){
			drawChain(g, (BranchingBody) c.getBody());
			return;
		}
		for(Geometry geometry : geometries){
			if(geometry == null) return;
			if(geometry instanceof Sphere) drawSphere(g, geometry, c.getBody());
		}
	}

	public void drawCapsular(Graphics g, CapsularBody body){
		double radius = body.getRadius();
		double[] point_a = body.parent_geometry.getMassLocation();
		double[] point_b = body.second_geometry.getMassLocation();
		double[] line = Matrix.subtract(point_b, point_a);
		double[] orientation = Matrix.normalize(line);

		double[] point_a_line = Matrix.add(point_a, Matrix.scalarMult(radius, orientation));
		double[] point_b_line = Matrix.subtract(point_b, Matrix.scalarMult(radius, orientation));

		g.setColor(resolveColour(body));
		drawCircle(new Vector3d(point_a), radius);
		drawCircle(new Vector3d(point_b), radius);
		if(Maths.areEquivalent(line, World.getInstance().getShortestVectorBetween(point_b, point_a)))
			drawLine(new Vector3d(point_a_line), new Vector3d(point_b_line), (int) (radius * 2));
	}

	public void drawChain(Graphics g, iBody body){
		double radius = body.getRadius();
		ArrayList<Geometry> geometries = body.getFullBody();

		ArrayList<Long> drawn = new ArrayList<>();
		for(Geometry geometry : geometries){
			for(PhysicalBond bond : geometry.getPhysicalBonds()){
				if(!bond.isBondOfType("internal_bond") && !bond.isBondOfType("internal_branching_bond"))
					continue;

				// get the bond partner
				Geometry paired_geometry = bond.getOppositeGeometry(geometry);

				if(geometry.getId() <= paired_geometry.getId())
					continue;

				double[] point_a = geometry.getMassLocation();
				double[] point_b = paired_geometry.getMassLocation();
				double[] line = Matrix.subtract(point_b, point_a);
				double[] orientation = Matrix.normalize(line);

				double[] point_a_line = Matrix.add(point_a, Matrix.scalarMult(radius, orientation));
				double[] point_b_line = Matrix.subtract(point_b, Matrix.scalarMult(radius, orientation));

				g.setColor(body.getColor());

				if(!drawn.contains(geometry.getId())){
					drawCircle(new Vector3d(point_a), radius);
					drawn.add(geometry.getId());
				}

				if(!drawn.contains(paired_geometry.getId())){
					drawCircle(new Vector3d(point_b), radius);
					drawn.add(paired_geometry.getId());
				}

				if(bond.bond_geometry.equals("tubular"))
					//if(Matrix.norm(line) > geometry.getRadius() + paired_geometry.getRadius())
						if(Maths.areEquivalent(line, World.getInstance().getShortestVectorBetween(point_b, point_a)))
							drawLine(new Vector3d(point_a_line), new Vector3d(point_b_line), (int) (radius * 2));
			}
		}
	}

	public Color resolveColour(iBody body){
		boolean render_pressure = true;

		if(render_pressure){
			int r = (int) body.getPressure() * factor;
			r = r > 255 ? 255 : r;
			return new Color(r, 10, 10, 255);
		}else
			return body.getColor();
	}


	public void drawSphere(Graphics g, Geometry geometry, iBody body){
		g.setColor(resolveColour(body));
		drawCircle(new Vector3d(geometry.getSoNode().getPosition()), geometry.getDiameter() / 2);
	}

	/** Getters and setters **/
	public String getSpeciesID() {
		return species_id;
	}
	public void setSpeciesID(String bacteriaType) {
		this.species_id = bacteriaType;
	}
}
