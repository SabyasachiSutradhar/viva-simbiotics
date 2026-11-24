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

import cx3dp.Param;
import cx3dp.gui.Vector3d;
import cx3dp.spacialOrganisation.Iterator;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.PartitionManager;

import java.awt.Color;
import java.awt.Graphics;

public class NodeDrawer extends Drawer {


    public NodeDrawer(){
        super();
        this.drawer_id = "NodeDrawer";
    }

    @Override
    public void draw(Graphics g){
        long currentmarked = Long.MAX_VALUE;

        //String text = GUIFrame.getCurrent().getMarking().getText();
        //currentmarked = Long.parseLong(text);

        Color c = g.getColor();
        g.setColor(Color.red);
        for(PartitionManager p : PartitionManagerResolver.I().getLocalPartitions()){

            synchronized(p){
                if(p.count() == 0) continue;
                Iterator iter = p.getIterator();
                iter.next();
                while(!iter.isAtEnd()){
                    if(iter.getCurrent().address == currentmarked){
                        g.setColor(Param.VIOLET);
                        drawCircle(new Vector3d(iter.getCurrent().getPosition()), 3);
                        iter.next();
                    }else{
                        //						ObjectReference temp = ORR.getInstance().get(iter.getCurrent().address);
                        g.setColor(Color.red);
                        drawCircle(new Vector3d(iter.getCurrent().getPosition()), 0.01);
                        //						g.setColor(Color.blue);
                        //						drawCircle(old Vector3d(temp.getPosition()), 0.5);
                        //						g.setColor(Color.black);
                        //						drawString(old Vector3d(iter.getCurrent().getPosition()), iter.getCurrent().address+": "+iter.getCurrent().partitionId);
                        iter.next();
                    }

                }
            }
        }
        g.setColor(c);


    }


}
