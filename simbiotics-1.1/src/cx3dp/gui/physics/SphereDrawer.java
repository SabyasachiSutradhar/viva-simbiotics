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
import cx3dp.spacialOrganisation.PartitionManager;
import cx3dp.spacialOrganisation.slot.DirtyLinkedList;
import cx3dp.spacialOrganisation.slot.Slot;
import cx3dp.gui.Vector3d;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.library.geometry.Sphere;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.ObjectReference;

import java.awt.Color;
import java.awt.Graphics;


public class SphereDrawer extends Drawer {

    public SphereDrawer(){
        super();
        this.drawer_id = "Physical Spheres";
    }

    public void draw(Graphics g){
        Color c = g.getColor();
        g.setColor(Color.black);
        //		drawCuboid(cube);
        for(PartitionManager p : PartitionManagerResolver.I().getLocalPartitions()){
            Slot s = (Slot) p.list;

            System.out.println("size of p.list: " + ((Slot) p.list).getSize());
            if(s == null)
                continue;
            int[] k = s.res;
            int[] i = new int[3];
            int n = 0;
            for(i[0] = 0; i[0] < k[0]; i[0]++){
                for(i[1] = 0; i[1] < k[1]; i[1]++){
                    for(i[2] = 0; i[2] < k[2]; i[2]++){
                        System.out.println("n: " + (n++));


                        //								g.setColor(Color.gray);
                        //								drawCuboid(s.getSlotCuboid(i));
                        if(s.doesSlotContain(i)){

                            DirtyLinkedList<ObjectReference> temp = s.getSlotContent(i);
                            for(int f = 0; f < temp.size(); f++){
                                PhysicalNode node = p.getPhysicalNode(temp.get(f));
                                if(!node.isGeometric()) continue;
                                if(node instanceof Sphere){
                                    processView((Sphere) node, g);
                                }


                            }
                        }


                    }

                }


            }

        }
        g.setColor(c);
    }

    public void processView(Sphere s, Graphics g){
        g.setColor(s.getColor());
        drawCircle(new Vector3d(s.getSoNode().getPosition()), s.getDiameter() / 2);
    }

}
