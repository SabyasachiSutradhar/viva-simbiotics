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
import cx3dp.utilities.Line;
import cx3dp.utilities.Matrix;
import simbiotics.core.model.World;

import java.awt.*;
import java.util.HashMap;
import java.util.Map;

public class CollisionLineDrawer extends Drawer {

	HashMap<Line, Color> lines = new HashMap<>();

	public synchronized void addLine(double[] a, double[] b, Color color){
		lines.put(new Line(a, b), color);
	}

	public CollisionLineDrawer(){
		super();
		this.drawer_id = "Collision lines";
	}

	@Override
	public void draw(Graphics g) {
		g.setColor(Color.RED);
		for(Map.Entry<Line, Color> line : lines.entrySet()){
			g.setColor(line.getValue());

			double[] l = Matrix.subtract(line.getKey().getA(), line.getKey().getB());

			boolean bond_passes_through_boundary = false;
			double[] world_max = World.getInstance().getMaxBounds();
			for(int i = 0; i < l.length; i++)
				if(Math.abs(l[i]) > world_max[i]){
					bond_passes_through_boundary = true;
					break;
				}

			if(bond_passes_through_boundary) continue;

			drawLine(new Vector3d(line.getKey().getA()), new Vector3d(line.getKey().getB()));
		}
	}

	public void refresh(){
		lines = new HashMap<>();
	}
}
