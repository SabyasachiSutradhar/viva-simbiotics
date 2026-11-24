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

package cx3dp.gui.physics;

import simbiotics.visualisation.graphics.drawers.Drawer;
import simbiotics.core.objects.PhysicalNode;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.ObjectReference;
import cx3dp.spacialOrganisation.PartitionManager;
import cx3dp.spacialOrganisation.slot.DirtyLinkedList;
import cx3dp.spacialOrganisation.slot.Slot;

import java.awt.Color;
import java.awt.Graphics;



public class RodDrawer extends Drawer{

	public RodDrawer()
	{
		super();
		this.drawer_id = "Physical Rods";
	}

	public void draw(Graphics g) {
		Color c = g.getColor();
		g.setColor(Color.black);
		//		drawCuboid(cube);
		try
		{
			for(PartitionManager p: PartitionManagerResolver.I().getLocalPartitions())
			{
				Slot s = (Slot)p.list;
				if(s ==null) continue;
				int [] k=s.res;
				int [] i = new int[3];
				for(i[0] = 0; i[0] < k[0]; i[0]++){
					for(i[1] = 0; i[1] < k[1]; i[1]++){
						for(i[2] = 0; i[2] < k[2]; i[2]++){
							try{
								if(s.doesSlotContain(i)){
									DirtyLinkedList<ObjectReference> temp = s.getSlotContent(i);
									for(int f = 0; f < temp.size(); f++){
										try{
											PhysicalNode node = p.getPhysicalNode(temp.get(f));
			/**								if(node instanceof Rod)
											processView((Rod)node,g);   				**/
											
										}catch (Exception e) {
											System.out.println("RodDrawer: failed getting a physical rod and drawing it");
										}
									}
								}
							}
							catch(Exception e){
								System.out.println("RodDrawer: dirty linked list failed");
							}

						}

					}


				}

			}
		}catch (Exception e) {
			System.out.println("RodDrawer: partition manager failed");
		}
		g.setColor(c);
	}

	// commented out because rod was deleted - adapt for new rod
	/**public void processView(Rod r,Graphics g){
		g.setColor(r.getColor());
		drawRod(new Vector3d(r.getLocationOfPointA()), new Vector3d(r.getLocationOfPointB()), r.getDiameter()/2);
	}	**/

}
