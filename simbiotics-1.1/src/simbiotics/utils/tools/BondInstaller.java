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

package simbiotics.utils.tools;

import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import cx3dp.spacialOrganisation.*;

/**
 * Created by jonny on 03/07/15.
 */
public class BondInstaller {
    private Geometry geometry;
    private ObjectReference other_geometry_obj_ref;
    private String bond_type;
    private long other_geometry_id;
    private long other_geometry_ref_address;
    private double[] other_geometry_position;
    private double spring_constant;

    /** Constructors **/
    public BondInstaller(Geometry geometry, long other_geometry_id, double spring_constnat){
        setGeometry(geometry);
        setOtherGeometryID(other_geometry_id);
        setSpringConstant(spring_constnat);
    }
    public BondInstaller(Geometry geometry, ObjectReference other_geometry_obj_ref, double spring_constnat){
        setGeometry(geometry);
        this.other_geometry_obj_ref = other_geometry_obj_ref;
        setSpringConstant(spring_constnat);
    }
    public BondInstaller(Geometry geometry, long other_geometry_id, double[] position, double spring_constnat){
        setGeometry(geometry);
        setOtherGeometryID(other_geometry_id);
        setOtherGeometryPosition(position);
        setSpringConstant(spring_constnat);
    }
    public BondInstaller(Geometry geometry, long other_geometry_id, String bond_type, long other_geometry_ref_address, double[] position, double spring_constant){
        setGeometry(geometry);
        setOtherGeometryID(other_geometry_id);
        setBondType(bond_type);
        setOtherGeometryRefAddress(other_geometry_ref_address);
        setOtherGeometryPosition(position);
        setSpringConstant(spring_constant);
    }

    /** Install the bond into both geometries **/
    public void install(){
        if(bond_type == "cell_surface"){
            PhysicalBond new_bond = new PhysicalBond(geometry, other_geometry_position, spring_constant);
            geometry.physical_bonds.add(new_bond);
            new_bond.apply();
            return;
        }

        ObjectReference obj_ref = ORR.I().get(other_geometry_ref_address);
        AbstractPartitionManager pm = PartitionManagerResolver.I().getByCoordinate(obj_ref.getPosition());
        Geometry other_geometry = (Geometry)pm.getPhysicalNode(obj_ref);

        if(other_geometry == null)
            System.out.println("BondInstaller.install() : Error! Other geometry is null.");

        PhysicalBond new_bond = new PhysicalBond(geometry, other_geometry, spring_constant);
        geometry.physical_bonds.add(new_bond);
        other_geometry.physical_bonds.add(new_bond);
        new_bond.apply();
    }

    /** Getters and setters **/
    public Geometry getGeometry() {
        return geometry;
    }
    public void setGeometry(Geometry geometry) {
        this.geometry = geometry;
    }
    public long getOtherGeometryID() {
        return other_geometry_id;
    }
    public void setOtherGeometryID(long other_geometry_id) {
        this.other_geometry_id = other_geometry_id;
    }
    public long getOtherGeometryRefAddress() {
        return other_geometry_ref_address;
    }
    public void setOtherGeometryRefAddress(long other_geometry_ref_address) {
        this.other_geometry_ref_address = other_geometry_ref_address;
    }
    public double[] getOtherGeometryPosition() {
        return other_geometry_position;
    }
    public void setOtherGeometryPosition(double[] other_geometry_position) {
        this.other_geometry_position= other_geometry_position;
    }
    public double getSpringConstant() {
        return spring_constant;
    }
    public void setSpringConstant(double spring_constant) {
        this.spring_constant = spring_constant;
    }
    public void setBondType(String bond_type){
        this.bond_type = bond_type;
    }
    public String getBondType(){
        return bond_type;
    }
}
