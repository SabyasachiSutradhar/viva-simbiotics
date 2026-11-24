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

import java.awt.Color;
import java.awt.Graphics;

public class AxisDrawer extends Drawer {
	private Vector3d
		origin,
		x, y, z;
	
	public AxisDrawer(double origin){
		this(origin, origin, origin);
		this.drawer_id = "Axis";
	}
	
	public AxisDrawer(double ox, double oy, double oz){
		 origin = new Vector3d(ox, oy, oz);
		 x = origin.plus(new Vector3d(80, 0, 0));
		 y = origin.plus(new Vector3d(0, 80, 0));
		 z = origin.plus(new Vector3d(0, 0, 80));
	}
	
	@Override
	public void draw(Graphics g) {
		g.setColor(ColourSchemeManager.axis_colour);
		drawLine(origin, x);
		drawLine(origin, y);
		drawLine(origin, z);
		drawCircle(origin, 3);
		g.setColor(Color.WHITE);
		drawString(x, "X");
		drawString(y, "Y");
		drawString(z, "Z");
	}

}
