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
import cx3dp.gui.simulation.OutD;
import cx3dp.spacialOrganisation.ObjectReference;
import cx3dp.spacialOrganisation.PartitionManager;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.slot.DirtyLinkedList;
import cx3dp.spacialOrganisation.slot.Slot;
import cx3dp.utilities.Cuboid;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.library.geometry.Sphere;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.ArrayList;


public class PopulationSliceDrawer extends Drawer {


    public static Cuboid cube = genCube();
    public static double offset = 0;
    public static double thickness = 5;


    public static Cuboid genCube(){
        return new Cuboid(new double[]{-4000, -4000, offset - thickness}, new double[]{4000, 4000, offset + thickness});
    }

    public PopulationSliceDrawer(int i){
        this(true);
        thickness = i;
        cube = genCube();
    }

    public PopulationSliceDrawer(boolean colour_others){
        super();
        cube = genCube();
        this.colour_others = colour_others;
        this.drawer_id = "Slice Spheres";
    }

    @Override
    public void draw(Graphics g){
        Color c = g.getColor();
        g.setColor(Color.black);
        //		drawCuboid(cube);

        ArrayList<Long> cells_in_slice = new ArrayList<>();

        try{
            for(PartitionManager p : PartitionManagerResolver.I().getLocalPartitions()){
                if(cube.intersects(p.partition_address)){
                    Slot s = (Slot) p.list;
                    if(s == null) continue;
                    int[] k = s.res;
                    int[] i = new int[3];
                    for(i[0] = 0; i[0] < k[0]; i[0]++){
                        for(i[1] = 0; i[1] < k[1]; i[1]++){
                            for(i[2] = 0; i[2] < k[2]; i[2]++){


                                if(cube.intersects(s.getSlotCuboid(i))){
                                    try{
                                        //								g.setColor(Color.gray);
                                        //								drawCuboid(s.getSlotCuboid(i));
                                        if(s.doesSlotContain(i)){

                                            DirtyLinkedList<ObjectReference> temp = s.getSlotContent(i);
                                            for(int f = 0; f < temp.size(); f++){
                                                try{
                                                    PhysicalNode node = p.getPhysicalNode(temp.get(f));
                                                    if(node instanceof Sphere){

                                                        if(cube.containsCoordinates(node.getSoNode().getPosition())){
                                                            cells_in_slice.add(((Sphere) node).getId());
                                                            processView((Sphere) node, g, ((Sphere) node).getColor());
                                                        }
                                                    }
                                                }catch(Exception e){

                                                }

                                            }
                                        }
                                    }catch(Exception e){
                                        System.out.println("fail");
                                    }
                                }
                            }

                        }
                    }

                }

            }
        }catch(Exception e){
            System.out.println("");
        }

        ArrayList<iAgent> cells = World.getInstance().getCellList();

        for(int i = 0; i < cells.size(); i++){
            iAgent cell = cells.get(i);

            if(cell == null)
                continue;

            if(cells_in_slice.contains(cell.getBody().getId()))
                continue;

            drawCell(g, cell);
        }

        g.setColor(c);
    }

    /**
     * Draw an individual cell
     **/
    public void drawCell(Graphics g, iAgent c){
        Geometry geometry = c.getGeometry();
        if(geometry == null) return;
        if(geometry instanceof Sphere) processView((Sphere) geometry, g, colour_others ? new Color(c.getBody().getColor().getRed(), c.getBody().getColor().getGreen(), c.getBody().getColor().getBlue(), alpha) : colour_greyed);
    }

    int alpha = 25;
    Color colour_greyed = new Color(100, 100, 100, alpha);
    boolean colour_others = true;

    public void processView(Sphere s, Graphics g, Color colour){
        g.setColor(colour);
        drawCircle(new Vector3d(s.getSoNode().getPosition()), s.getDiameter() / 2);
    }

    @Override
    public void added(){
        GUIFrame.getCurrent().addKeyListener(key);
    }

    @Override
    public void removed(){
        GUIFrame.getCurrent().removeKeyListener(key);
    }

    public void setThickness(double t){
        thickness = t;
        cube = genCube();
    }

    public double getThickness(){
        return thickness;
    }

    transient KeyListener key = new KeyListener() {

        @Override
        public void keyTyped(KeyEvent e){

        }

        @Override
        public void keyReleased(KeyEvent e){
            switch(e.getKeyCode()){
                case 34:
                    offset += thickness * 2;
                    OutD.println("changed pos" + offset);
                    break;
                case 33:
                    offset -= thickness * 2;
                    OutD.println("changed poss" + offset);
                    break;
                case 77:
                    offset = 0;
                    thickness = 5;
                    break;
                case 79:
                    thickness += 5;
                    OutD.println("changed thickness" + thickness);
                    break;
                case 80:
                    thickness -= 5;
                    OutD.println("changed thickness" + thickness);
                    break;
            }
            cube = genCube();
            GUIFrame.getCurrent().repaint();

        }

        public void keyPressed(KeyEvent e){
            //			ShowConsoleOutput.println(e.getKeyCode());
        }
    };
}
