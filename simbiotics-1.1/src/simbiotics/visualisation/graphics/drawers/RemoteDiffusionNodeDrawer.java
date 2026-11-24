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
import cx3dp.physics.diffusion.DiffusionAddress;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import cx3dp.utilities.Rectangle;
import cx3dp.utilities.SomeColors;

import java.awt.Color;
import java.awt.Graphics;
import java.util.ArrayList;

public class RemoteDiffusionNodeDrawer extends Drawer{


	public RemoteDiffusionNodeDrawer()
	{
		super();
		SomeColors.initColorField();
		this.drawer_id = "Remote Diffusion Nodes";
	}
	@Override
	public void draw(Graphics g) {
		Color c = g.getColor();
	
		for (AbstractDiffusionNode pm : DiffusionNodeManager.getInstance().getRemoteDiffusionNodes()) {
			g.setColor(SomeColors.getColorAssociated(pm.getAddress().getHost().hashCode()));
			drawRemoteManager(g,pm.getAddress());
		}
		g.setColor(c);
	}
	
	private void drawRemoteManager(Graphics g, DiffusionAddress pm) {
		Vector3d rem = new Vector3d(new double[]{-10,-10,-10}); 
		for (Rectangle r : pm.getSides()) {
			ArrayList<Vector3d> temp = r.edges();
			drawLine(temp.get(0), temp.get(1));
			drawLine(temp.get(0), temp.get(2));
			drawLine(temp.get(3), temp.get(1));
			drawLine(temp.get(3), temp.get(2));
		}
		g.setColor(Color.black);
		drawString(new Vector3d(pm.getCenter()),pm.getOctId()); 
	//	drawString(old Vector3d(pm.getCenter()), pm.address+"");
		
	}
}
