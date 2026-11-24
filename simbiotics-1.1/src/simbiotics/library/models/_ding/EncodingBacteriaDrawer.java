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

package simbiotics.library.models._ding;

import cx3dp.gui.Vector3d;
import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.utils.tools.model_encoding.CellEncoding;

import java.awt.*;
import java.util.ArrayList;


public class EncodingBacteriaDrawer extends Drawer {
	private String cell_type;

	/** Constructor **/
	public EncodingBacteriaDrawer(){
		super();
		this.drawer_id = cell_type;
	}

	/** Draw all the cells of the defined type **/
	public void draw(Graphics g){
		Color c = g.getColor();
		try{
			ArrayList<CellEncoding> cells = ImageRenderer.population_encoding.getCastedInstances();

			for(int i = 0; i < cells.size(); i++){
				CellEncoding cell = cells.get(i);
				if(cell == null)
					continue;
				drawCell(g, cell);
			}
		}catch(Exception e){
			e.printStackTrace();
			System.out.println("EncodingBacteriaDrawer: error! could not draw a cell instance");
		}
		g.setColor(c);
	}

	/** Draw an individual cell **/
	public void drawCell(Graphics g, CellEncoding c){
		g.setColor(c.<Color> getData("colour"));
		drawCircle(new Vector3d(c.<double[]>getData("position")), c.<Double>getData("radius"));
	}

	/** Getters and setters **/
	public String getCellType() {
		return cell_type;
	}
	public void setCellType(String cell_type) {
		this.cell_type = cell_type;
	}
}
