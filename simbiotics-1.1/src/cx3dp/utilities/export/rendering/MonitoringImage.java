/*
Copyright (C) 2009 Frédéric Zubler, Rodney J. Douglas,
Dennis Göhlsdorf, Toby Weston, Andreas Hauri, Roman Bauer,
Sabina Pfister & Adrian M. Whatley.

This file is part of CX3D.

CX3D is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

CX3D is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with CX3D.  If not, see <http://www.gnu.org/licenses/>.
*/

package cx3dp.utilities.export.rendering;
import simbiotics.visualisation.graphics.drawers.*;
import simbiotics.visualisation.graphics.render.GUICanvas;
import simbiotics.visualisation.graphics.render.GUIFrame;
import cx3dp.gui.RoiDrawer;
import cx3dp.gui.XDir;
import cx3dp.gui.YDir;
import cx3dp.gui.ZDir;
import cx3dp.gui.biology.CellModuleDrawer;
import cx3dp.gui.physics.ShowNeighbors;
import cx3dp.gui.physics.SphereDrawer;
import simbiotics.visualisation.graphics.drawers.NodeDrawer;
import simbiotics.core.model.World;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.Serializable;
import java.util.ArrayList;

public class MonitoringImage implements Serializable {

	public ArrayList<Drawer> drawers_applied = new ArrayList<Drawer>(); 
	public GUICanvas component;


	public MonitoringImage() {
		component = new GUICanvas();
	}


	public Rectangle getDrawingDimension()
	{
		return component.getBounds();
	}

	public void addDrawer(final Drawer d,boolean show)
	{
		if(show)
		{
			drawers_applied.add(d);
			d.setCanvas(component);
		}
		component.setDrawersApplied(drawers_applied);

	}

	public void removeDrawer(final Drawer d,boolean show)
	{
		drawers_applied.remove(d);
	}

	
	public synchronized void renderBackground(BufferedImage bufferedImage)
	{
		Graphics2D g2d = bufferedImage.createGraphics();
		g2d.setColor(Color.white);
		g2d.fillRect(0, 0, bufferedImage.getWidth(), bufferedImage.getHeight());
	}

	public synchronized void render(BufferedImage bufferedImage ){
		Graphics2D g2d = bufferedImage.createGraphics();
		component.paint(g2d);
	}



	public static MonitoringImage getStandardImageDrawSetup()
	{
		MonitoringImage t = new MonitoringImage();
    	t.addDrawer(new XDir(),true);
    	t.addDrawer(new YDir(),true);
    	t.addDrawer(new ZDir(),true);
	
		t.addDrawer(new PartitionDrawer(),true);
		t.addDrawer(new PartitionNumberDrawer(),false);
		t.addDrawer(new NodeDrawer(), false);

		t.addDrawer(new ShowNeighbors(), false);
		t.addDrawer(new SphereDrawer(), true);
		t.addDrawer(new CellModuleDrawer(), false);

		t.addDrawer(new PartitionNeighbourDrawer(), false);
		t.addDrawer(new BoundariesDrawer(), true);
		t.addDrawer(new SphereSliceDrawer(), false);
		t.addDrawer(new InteractionDrawer(), false);
		t.addDrawer(new NodeDrawer(),false);
		t.addDrawer(new SpaceNodePositionDrawer(),false);
		t.addDrawer(new ForceDrawer(), false);
		t.addDrawer(new RoiDrawer(), true);


		return t;
	}

	private ArrayList<String> substances = new ArrayList<String>();

	public void addAllExtracellularSubstances()
	{
		for (String s : World.getInstance().getChemicalMap().keySet()) {
			if(!substances.contains(s))
			{
				substances.add(s);
				this.addDrawer(new ChemicalDrawer(s), false);
				this.addDrawer(new ConcentrationDrawerNumbers(s), true);
				this.addDrawer(new GradientDrawer(s), false);
			}
		}
	}


	public void setViewingSize720p()
	{
		component.setViewingSize( 1280, 720);
	}
	
	public void setViewingSize1080p()
	{
		component.setViewingSize( 1920, 1080);
	}
	
	public void setViewingSizePal()
	{
		component.setViewingSize(  640, 480);
	}


	public static MonitoringImage getMImageFromGui()
	    {
		   MonitoringImage I = new MonitoringImage();
		   for(Drawer d : GUIFrame.getCurrent().drawers_applied)
		   {
			   I.addDrawer(d, true);
		   }
		   return I;
	    }

}