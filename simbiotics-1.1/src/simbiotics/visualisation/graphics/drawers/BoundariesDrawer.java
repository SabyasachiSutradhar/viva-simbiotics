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

import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import cx3dp.gui.Vector3d;
import cx3dp.simulation.SimulationState;
import cx3dp.utilities.Cuboid;
import cx3dp.utilities.Line;

import java.awt.*;
import java.util.ArrayList;

public class BoundariesDrawer extends Drawer{


	public BoundariesDrawer(){
		super();
		this.drawer_id = "Boundaries";
	}
	@Override
	public void draw(Graphics g) {
		g.setColor(ColourSchemeManager.boundaries_colour);
		Cuboid c = new Cuboid(SimulationState.getLocal().min_boundary, SimulationState.getLocal().max_boundary);
		ArrayList<Line> temp = c.getLines();

		Stroke stroke = ((Graphics2D)g).getStroke();

		for(Line l : temp)
			drawLine(new  Vector3d(l.getA()), new  Vector3d(l.getB()), 0.1);

		((Graphics2D) g).setStroke(stroke);
	}
}
