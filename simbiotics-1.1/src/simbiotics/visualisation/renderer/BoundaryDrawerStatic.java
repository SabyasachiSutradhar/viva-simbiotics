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
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import cx3dp.gui.Vector3d;
import cx3dp.utilities.Cuboid;
import cx3dp.utilities.Line;

import java.awt.*;
import java.util.ArrayList;


public class BoundaryDrawerStatic extends Drawer {


    double[] max;
    double[] min;

	/** Constructor **/
	public BoundaryDrawerStatic(double[] max, double[] min){
		super();
		this.drawer_id = "boundary_drawer";
        this.min = min;
        this.max = max;
	}

	/** Draw all the cells of the defined type **/
	public void draw(Graphics g){
        g.setColor(ColourSchemeManager.boundaries_colour);
        Cuboid cuboid = new Cuboid(min, max);
        ArrayList<Line> lines = cuboid.getLines();
        for(Line line : lines)
            drawLine(new Vector3d(line.getA()), new Vector3d(line.getB()));
	}
}
