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

import cx3dp.utilities.Matrix;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.interfaces.iBody;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.library.morphologies.BranchingBody;
import simbiotics.library.morphologies.CapsularBody;
import simbiotics.library.morphologies.ChainedBody;
import simbiotics.library.geometry.Sphere;
import cx3dp.gui.Vector3d;
import cx3dp.spacialOrganisation.ObjectReference;
import cx3dp.spacialOrganisation.PartitionManager;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import cx3dp.spacialOrganisation.slot.DirtyLinkedList;
import cx3dp.spacialOrganisation.slot.Slot;
import cx3dp.utilities.Cuboid;
import simbiotics.utils.maths.Maths;

import java.awt.*;
import java.util.ArrayList;


public class ZStackDrawer extends Drawer {


    public Cuboid cube = genCube();
    public double offset = 0;
    public double thickness = 0.1;
    public boolean render_grid;
    public boolean render_cube;

    public ZStackDrawer(){
        super();
        cube = genCube();
        this.drawer_id = "Z stack";
    }

    @Override
    public void draw(Graphics g){

        Color c = g.getColor();
        for(PartitionManager p : PartitionManagerResolver.I().getLocalPartitions()){
            if(!cube.intersects(p.partition_address)) continue;
            Slot s = (Slot) p.list;
            if(s == null) continue;
            int[] k = s.res;
            int[] i = new int[3];
            for(i[0] = 0; i[0] < k[0]; i[0]++){
                for(i[1] = 0; i[1] < k[1]; i[1]++){
                    for(i[2] = 0; i[2] < k[2]; i[2]++){
                        if(!cube.intersects(s.getSlotCuboid(i))) continue;
                        if(!s.doesSlotContain(i)) continue;

                        if(render_grid){
                            g.setColor(Color.gray);
                            drawCuboid(s.getSlotCuboid(i));
                        }

                        DirtyLinkedList<ObjectReference> temp = s.getSlotContent(i);
                        for(int f = 0; f < temp.size(); f++){
                            PhysicalNode node = p.getPhysicalNode(temp.get(f));
                            if(!(node instanceof Sphere)) continue;
                            processView((Sphere) node, g);
                        }
                    }
                }
            }

            if(render_cube){
                g.setColor(Color.RED);
                drawCuboid(cube);
            }

        }
        g.setColor(c);
    }

    public void processViewOld(Sphere s, Graphics g){
        if(!cube.containsCoordinates(s.getSoNode().getPosition())) return;
        g.setColor(s.getColor());
        drawCircle(new Vector3d(s.getSoNode().getPosition()), s.getDiameter() / 2);
    }

    public void processView(Sphere s, Graphics g){
        if(!cube.containsCoordinates(s.getSoNode().getPosition())) return;
        drawCell(g, (iAgent) s.getAgent());
    }

    /** Draw an individual cell **/
    public void drawCell(Graphics g, iAgent c){
        ArrayList<Geometry> geometries = c.getFullBody();

        if(c.getBody() instanceof CapsularBody){
            drawCapsular(g, (CapsularBody) c.getBody());
            return;
        }
        if(c.getBody() instanceof ChainedBody){
            drawChain(g, (ChainedBody) c.getBody());
            return;
        }
        if(c.getBody() instanceof BranchingBody){
            drawChain(g, (BranchingBody) c.getBody());
            return;
        }
        for(Geometry geometry : geometries){
            if(geometry == null) return;
            if(geometry instanceof Sphere) drawSphere(g, geometry);
        }
    }

    public void drawCapsular(Graphics g, CapsularBody body){
        double radius = body.getRadius();
        double[] point_a = body.parent_geometry.getMassLocation();
        double[] point_b = body.second_geometry.getMassLocation();
        double[] line = Matrix.subtract(point_b, point_a);
        double[] orientation = Matrix.normalize(line);

        double[] point_a_line = Matrix.add(point_a, Matrix.scalarMult(radius, orientation));
        double[] point_b_line = Matrix.subtract(point_b, Matrix.scalarMult(radius, orientation));

        g.setColor(resolveColour(body));
        drawCircle(new Vector3d(point_a), radius);
        drawCircle(new Vector3d(point_b), radius);
        if(Maths.areEquivalent(line, World.getInstance().getShortestVectorBetween(point_b, point_a)))
            drawLine(new Vector3d(point_a_line), new Vector3d(point_b_line), (int) (radius * 2));
    }

    public Color resolveColour(iBody body){
        boolean render_pressure = true;

        if(render_pressure){
            int r = (int) body.getPressure() * 10;
            r = r > 255 ? 255 : r;
            return new Color(r, 10, 10, 255);
        }else
            return body.getColor();
    }

    public void drawChain(Graphics g, iBody body){
        double radius = body.getRadius();
        ArrayList<Geometry> geometries = body.getFullBody();

        ArrayList<Long> drawn = new ArrayList<>();
        for(Geometry geometry : geometries){
            for(PhysicalBond bond : geometry.getPhysicalBonds()){
                if(!bond.isBondOfType("internal_bond") && !bond.isBondOfType("internal_branching_bond"))
                    continue;

                // get the bond partner
                Geometry paired_geometry = bond.getOppositeGeometry(geometry);

                if(geometry.getId() <= paired_geometry.getId())
                    continue;

                double[] point_a = geometry.getMassLocation();
                double[] point_b = paired_geometry.getMassLocation();
                double[] line = Matrix.subtract(point_b, point_a);
                double[] orientation = Matrix.normalize(line);

                double[] point_a_line = Matrix.add(point_a, Matrix.scalarMult(radius, orientation));
                double[] point_b_line = Matrix.subtract(point_b, Matrix.scalarMult(radius, orientation));

                g.setColor(body.getColor());

                if(!drawn.contains(geometry.getId())){
                    drawCircle(new Vector3d(point_a), radius);
                    drawn.add(geometry.getId());
                }

                if(!drawn.contains(paired_geometry.getId())){
                    drawCircle(new Vector3d(point_b), radius);
                    drawn.add(paired_geometry.getId());
                }

                if(bond.bond_geometry.equals("tubular"))
                    //if(Matrix.norm(line) > geometry.getRadius() + paired_geometry.getRadius())
                    if(Maths.areEquivalent(line, World.getInstance().getShortestVectorBetween(point_b, point_a)))
                        drawLine(new Vector3d(point_a_line), new Vector3d(point_b_line), (int) (radius * 2));
            }
        }
    }

    public void drawSphere(Graphics g, Geometry geometry){
        g.setColor(geometry.getColor());
        drawCircle(new Vector3d(geometry.getSoNode().getPosition()), geometry.getDiameter() / 2);
    }


    public Cuboid genCube(){
        double max_x = World.getInstance().getMaxBounds()[0];
        double max_z = World.getInstance().getMaxBounds()[2];
        return new Cuboid(new double[]{-max_x, offset - thickness, -max_z}, new double[]{max_x, offset + thickness, max_z});
    }

    public void renderGridToggle(){
        render_grid = !render_grid;
    }

    public void renderCubeToggle(){
        render_cube = !render_cube;
    }

    public void modOffset(double mod){
        offset += mod;
        cube = genCube();
    }

    public void setOffset(double offset){
        this.offset = offset;
        cube = genCube();
    }

    public double getOffset(){
        return offset;
    }

    public void modThickness(double mod){
        thickness += mod;
        cube = genCube();
    }

    public void setThickness(double t){
        thickness = t;
        cube = genCube();
    }

    public double getThickness(){
        return thickness;
    }
}
