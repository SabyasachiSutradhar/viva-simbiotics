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

import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.library.models._ding.ImageRenderer;
import cx3dp.gui.Vector3d;
import simbiotics.plugs.interfaces.iEncoding;

import java.awt.*;
import java.util.ArrayList;


public class BacteriaDrawerStatic extends Drawer {
	private String species_id;
	public ImageRenderer renderer;
	/** Constructor **/
	public BacteriaDrawerStatic(){
		super();
		this.drawer_id = species_id;
	}
	public BacteriaDrawerStatic(ImageRenderer renderer){
		super();
		this.drawer_id = species_id;
		this.renderer = renderer;
	}
	/** Draw all the cells of the defined type **/
	public void draw(Graphics g){
		Color c = g.getColor();
		try{
			ArrayList<iEncoding> cells = null;

			if(renderer != null)
				cells = (ArrayList<iEncoding>) renderer.population_encoding.getInstances().values();
			if(cells == null)
				cells = (ArrayList<iEncoding>) PopulationRenderer.population_encoding.getInstances().values();
			//if(cells == null)
			//	cells = PopulationGeometryRenderer.population_encoding.getCastedInstances();

			for(int i = 0; i < cells.size(); i++){
				iEncoding cell = cells.get(i);
				if(cell == null)
					continue;
				drawCell(g, cell);
			}
		}catch(Exception e){
			e.printStackTrace();
			System.out.println("BacteriaDrawer: error!");
		}
		g.setColor(c);
	}

	/** Draw an individual cell **/
	public void drawCell(Graphics g, iEncoding c){
		g.setColor(c.<Color>getData("colour"));
		drawCircle(new Vector3d(c.<double[]>getData("position")), c.<Double>getData("radius"));
	}

	/** Getters and setters **/
	public String getBacteriaType() {
		return species_id;
	}
	public void setBacteriaType(String bacteriaType) {
		this.species_id = bacteriaType;
	}
}
