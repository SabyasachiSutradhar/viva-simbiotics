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

package cx3dp.gui.spacialOrganisation;

import cx3dp.spacialOrganisation.ORR;
import cx3dp.spacialOrganisation.ObjectReference;
import cx3dp.spacialOrganisation.PartitionManager;
import cx3dp.spacialOrganisation.slot.Slot;
import cx3dp.utilities.Cuboid;
import cx3dp.utilities.Matrix;
import cx3dp.Param;
import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.visualisation.graphics.render.GUIFrame;
import cx3dp.gui.Vector3d;
import simbiotics.core.objects.PhysicalNode;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.SpaceNodeFacade;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;



public class DrawSlotGrid extends Drawer{

	
	private static  SpaceNodeFacade spacenode;
	public DrawSlotGrid()
	{
		super();
		this.drawer_id = "Slot drawer";
		
		
	}
	@Override
	public void draw(Graphics g) {

			//		try
//		{
			PartitionManager m=null;
			try{
//				ObjectReference temp =ORR.getInstance().get(14000449L);
				ObjectReference temp = ORR.I().get(1001443L);
				m = (PartitionManager)PartitionManagerResolver.I().resolve(temp.partition_id);
				PhysicalNode n = m.getPhysicalNode(temp);
				spacenode = n.getSoNode();
			}
			catch (Exception e) {
				// TODO: handle exception
			}
			if(m == null) return;
			synchronized (g) {
				
		
				Color c = g.getColor();
				g.setColor(Color.gray);
//				for (PartitionManager pm : PartitionManagerResolver.getInstance().getLocalPartitions()) {
//					recursiveDrawTree(g,pm);
//				//	drawString(old Vector3d(pm.getCenter()),pm.address+"");
//				}
				for (PartitionManager pm : m.getSerachPartitions()) {
//				for (PartitionManager pm : PartitionManagerResolver.getInstance().getLocalPartitions()) {
					if(pm.getAddress().intersectsWithSphere(spacenode.getPosition(),  getSpacenode().getRadius()+SpaceNodeFacade.current_max_radius))
					{
						recursiveDrawInRange(g,pm);
					}
				//	drawString(old Vector3d(pm.getCenter()),pm.address+"");
				}
				
				drawNeighbours(g);
				drawNode(g);
				g.setColor(c);
			}
//		}
//		catch (Exception e) {
//			ShowConsoleOutput.println("cause???");
//			
//		}
	}
	
	public void drawColoredSlot(Slot s,int x,int y, int z)
	{
		
		double [] start = Matrix.add(s.getLowerRightCornerBack(),
				new double[]{x * s.unit[0], y * s.unit[1], z * s.unit[2]});
		double [] end = Matrix.add(start,new double[]{s.unit[0],s.unit[1],s.unit[2]});
		Cuboid c = new Cuboid(start,end);
		drawCuboid(c);
		drawString(new Vector3d(c.getCenter()),x+" "+y+" "+z);
		
	}
	
	
	
//	private void recursiveDrawTree(Graphics g,PartitionManager d2) {
//			Slot s= (Slot)d2.list;
//			g.setColor(Color.gray);
//			for(int x = 0;x<s.slots.length;x++)
//			{
//				for(int y = 0;y<s.slots.length;y++)
//				{
//					for(int z = 0;z<s.slots.length;z++)
//					{
//						drawColoredSlot(s,x,y,z);
//					}
//				}
//			}
//		
//			
//	}
	
	
	
	private void recursiveDrawInRange(Graphics g,PartitionManager d2) {

		if(getSpacenode() == null) return;
		Slot s= (Slot)d2.list;
		g.setColor(Color.green);
		s.searchRange(getSpacenode().getPosition(), getSpacenode().getRadius()+SpaceNodeFacade.current_max_radius, this);
		
	
	}
	
	
	private void drawNode(Graphics g)
	{
		if(spacenode==null) return;
		g.setColor(Param.X_LIGHT_BLUE);
		drawCircle(new Vector3d(getSpacenode().getPosition()), 2);
		g.setColor(Param.X_LIGHT_BLUE);
		Vector3d start = new Vector3d(getSpacenode().getPosition());
		double r = getSpacenode().getRadius()+SpaceNodeFacade.current_max_radius;
		Vector3d end = start.plus(new Vector3d(r,r,r));
		start = start.minus(new  Vector3d(r,r,r));
		Cuboid c = new Cuboid(start.toArray(),end.toArray());
		drawCuboid(c);
	}
	
	private void drawNeighbours(Graphics g)
	{
		if(spacenode==null) return;
		g.setColor(Color.black);
		
		for (PhysicalNode n :spacenode.getNeighbours()) {
			drawLine(new Vector3d( n.getSoNode().getPosition()),new Vector3d(spacenode.getPosition()));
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
	public static void setSpacenode(SpaceNodeFacade spacenode) {
		if(DrawSlotGrid.spacenode==null)
		{
			DrawSlotGrid.spacenode = spacenode;
		}
		if(Matrix.norm(spacenode.getPosition())< Matrix.norm(DrawSlotGrid.spacenode.getPosition()))
		{
			DrawSlotGrid.spacenode = spacenode;
		}
//		GUIFrame.getCurrent().repaint();
	}
	public static SpaceNodeFacade getSpacenode() {
		return spacenode;
	}
	KeyListener key = new KeyListener() {
		
		@Override
		public void keyTyped(KeyEvent e) {
		
		}
		
		@Override
		public void keyReleased(KeyEvent e) {
			switch (e.getKeyCode()) {
//			case KeyEvent.VK_5:
//				coords[0] += 1;
//				
//				break;
//			case KeyEvent.VK_6:
//				coords[0] -= 1;
//				
//				break;
//			case KeyEvent.VK_7:
//				coords[1] += 1;
//				
//				break;
//			case KeyEvent.VK_8:
//				coords[1] -= 1;
//				break;
//			
			}
			GUIFrame.getCurrent().repaint();
			
		}
		
		public void keyPressed(KeyEvent e) {
//			ShowConsoleOutput.println(e.getKeyCode());
		}
	};
	
}
