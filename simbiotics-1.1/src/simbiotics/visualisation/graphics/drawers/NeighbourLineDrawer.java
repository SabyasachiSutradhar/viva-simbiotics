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
import cx3dp.utilities.Matrix;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.core.model.World;

import java.awt.*;
import java.util.Collection;

public class NeighbourLineDrawer extends Drawer {

    public double range = 20;

    public NeighbourLineDrawer(){
        super("neighbours");
    }

    @Override
    public void draw(Graphics g){
        Color c = g.getColor();
        g.setColor(Color.black);
        //drawLine(old Vector3d(old double[]{100,100,100}),old Vector3d(old double[]{-100,-100,-100}),10);
        Collection<Geometry> tempS = World.getInstance().getGeometryList();

        for(Geometry geometry : tempS){
           for(PhysicalNode node : geometry.getNeighboringPhysicalNodes(range)){
                g.setColor(Color.gray);
                double[] line = Matrix.subtract(geometry.getSoNodePosition(), node.getSoNodePosition());

                boolean bond_passes_through_boundary = false;
                double[] world_max = World.getInstance().getMaxBounds();
                for(int i = 0; i < line.length; i++)
                    if(Math.abs(line[i]) > world_max[i]){
                        bond_passes_through_boundary = true;
                        break;
                    }

                if(bond_passes_through_boundary) continue;
               if(geometry.getAgent().getBody().getBodyType().equals("singular"))
                   g.setColor(new Color(200, 200, 200, 100));
                else
                  g.setColor(new Color(0, 0, 0, 100)) ;
               drawLine(new Vector3d(geometry.getSoNodePosition()), new Vector3d(node.getSoNodePosition()));
/*
                        if(s.getAgent().getType().equals("eps"))
                            g.setColor(new Color(0, 200, 50, 100));
                        if(p.getOppositeGeometry(s).getAgent().getType().equals("cell") && s.getAgent().getType().equals("eps"))
                            g.setColor(new Color(56, 153, 200, 100));
                        if(p.getOppositeGeometry(s).getAgent().getType().equals("eps") && s.getAgent().getType().equals("cell"))
                            g.setColor(new Color(69, 144, 200, 100));
*/

            }
        }


        g.setColor(c);

    }
    /**
     @Override public void draw(Graphics g) {
     Color canvas = g.getColor();
     g.setColor(Color.black);
     //drawLine(old Vector3d(old double[]{100,100,100}),old Vector3d(old double[]{-100,-100,-100}),10);
     try{
     Collection<Sphere> tempS = World.getInstance().getPhysicalSphereList();
     for(Sphere s:tempS)
     {
     for (PhysicalBond p :s.getPhysicalBonds()) {
     try{
     g.setColor(Color.gray);
     drawLine(old Vector3d(p.getFirstEndLocation()),old Vector3d(p.getSecondEndLocation()));

     double percent = 100/p.getRestingLength()*p.getActualLength();
     percent = Maths.abs(percent-100);
     float a = (float)(1.0/p.getBreakingPointInPercent()*percent);
     if(a>1) OutD.println("bigger1"+p.getId());
     a = Maths.min(a, 1.0f);
     g.setColor(old Color(1.0f,0.0f,0.0f,a));
     drawLine(old Vector3d(p.getFirstEndLocation()),old Vector3d(p.getSecondEndLocation()));
     }
     catch (Exception e) {
     // TODO: handle exception
     }
     }


     }

     Collection<Rod> tempR = World.getInstance().getPhysicalRodList();
     for(Rod r:tempR)
     {
     for (PhysicalBond p :r.getPhysicalBonds()) {
     try{
     g.setColor(Color.gray);
     drawLine(old Vector3d(p.getFirstEndLocation()),old Vector3d(p.getSecondEndLocation()));

     double percent = 100/p.getRestingLength()*p.getActualLength();
     percent = Maths.abs(percent-100);
     float a = (float)(1.0/p.getBreakingPointInPercent()*percent);
     if(a>1) OutD.println("bigger1"+p.getId());
     a = Maths.min(a, 1.0f);
     g.setColor(old Color(1.0f,0.0f,0.0f,a));
     drawLine(old Vector3d(p.getFirstEndLocation()),old Vector3d(p.getSecondEndLocation()));
     }
     catch (Exception e) {
     // TODO: handle exception
     }
     }


     }
     }
     catch (Exception e) {
     // TODO: handle exception
     }
     g.setColor(canvas);

     }**/
}
