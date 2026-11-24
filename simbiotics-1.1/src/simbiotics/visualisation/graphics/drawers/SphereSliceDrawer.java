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

import simbiotics.visualisation.graphics.render.GUIFrame;
import cx3dp.gui.Vector3d;
import cx3dp.gui.simulation.OutD;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.library.geometry.Sphere;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.ObjectReference;
import cx3dp.spacialOrganisation.PartitionManager;
import cx3dp.spacialOrganisation.slot.DirtyLinkedList;
import cx3dp.spacialOrganisation.slot.Slot;
import cx3dp.utilities.Cuboid;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;


public class SphereSliceDrawer extends Drawer{



	public static Cuboid cube=genCube();
	public static double offset = 0;
	public static double thickness = 5;
	

	public static Cuboid genCube()
	{
		return new Cuboid(new double[]{-4000,-4000,offset-thickness},new double[]{4000,4000,offset+thickness});
	}

	public SphereSliceDrawer(int i)
	{
		this();
		thickness = i;
		cube = genCube();
	}
	
	public SphereSliceDrawer()
	{
		super();
		cube = genCube();
		this.drawer_id = "Slice Spheres";
	}
	@Override
	public void draw(Graphics g) {
		Color c = g.getColor();
		g.setColor(Color.black);
//		drawCuboid(cube);
		try
		{
		for(PartitionManager p: PartitionManagerResolver.I().getLocalPartitions())
		{
			if(cube.intersects(p.partition_address))
			{
				Slot s = (Slot)p.list;
				if(s ==null) continue;
				int [] k=s.res;
				int [] i = new int[3];
				for(i[0]=0;i[0]<k[0];i[0]++)
				{
					for(i[1]=0;i[1]<k[1];i[1]++)
					{
						for(i[2]=0;i[2]<k[2];i[2]++)
						{


							if(cube.intersects(s.getSlotCuboid(i)))
							{
								try
								{
//								g.setColor(Color.gray);
//								drawCuboid(s.getSlotCuboid(i));
								if(s.doesSlotContain(i))
								{
									
									DirtyLinkedList<ObjectReference> temp = s.getSlotContent(i);
									for(int f=0;f<temp.size();f++)
									{
										try
										{
											PhysicalNode node = p.getPhysicalNode(temp.get(f));
											if(node instanceof Sphere)
											{
												processView((Sphere)node,g);
											}
										}catch (Exception e) {
										
										}

									}
								}
								}
								catch(Exception e)
								{
									System.out.println("fail");
								}
							}
						}

					}
				}

			}

		}
		}catch (Exception e) {
			System.out.println("");
		}
		g.setColor(c);
	}


	public void processView(Sphere s,Graphics g)
	{
		
		if(cube.containsCoordinates(s.getSoNode().getPosition()))
		{
			g.setColor(s.getColor());
			drawCircle(new Vector3d(s.getSoNode().getPosition()), s.getDiameter() / 2);
//			g.setColor(Color.black);
//			drawString(old Vector3d(s.getSomaElement().getGeometry().getSoNode().getPosition()),s.getInterObjectForceCoefficient()+":"+s.getCellularElement().getCell().getType());
		}
	}

	@Override
	public void added()
	{
		GUIFrame.getCurrent().addKeyListener(key);
	}

	@Override
	public void removed()
	{
		GUIFrame.getCurrent().removeKeyListener(key);
	}
	
	public void setThickness(double t) {
		thickness = t;
		cube= genCube();
	}

	public double getThickness() {
		return thickness;
	}

	transient KeyListener  key = new KeyListener() {

		@Override
		public void keyTyped(KeyEvent e) {

		}

		@Override
		public void keyReleased(KeyEvent e) {
			switch (e.getKeyCode()) {
			case 34:
				offset+=thickness*2;
				OutD.println("changed pos"+offset);
				break;
			case 33:
				offset-=thickness*2;
				OutD.println("changed poss"+offset);
				break;
			case 77:
				offset = 0;
				thickness = 5;
				break;
			case 79:
				thickness += 5;
				OutD.println("changed thickness"+thickness);
				break;
			case 80:
				thickness -= 5;
				OutD.println("changed thickness"+thickness);
				break;
			}
			cube = genCube();
			GUIFrame.getCurrent().repaint();

		}

		public void keyPressed(KeyEvent e) {
			//			ShowConsoleOutput.println(e.getKeyCode());
		}
	};
}
