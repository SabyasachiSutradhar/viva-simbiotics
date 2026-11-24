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

package simbiotics.library.chemistry;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Device;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.model.World;
import simbiotics.library.geometry.Sphere;

import java.util.ArrayList;

/**
 * Created by jonny on 23/03/16.
 */
public class ChemicalSink extends Device {

    // substance id, location of source and secretion rate
    public double position_x = 0;
    public double position_y = 0;
    public double position_z = 0;
    public boolean active = true;
    public ArrayList<ChemicalFlux> fluxes = new ArrayList<>();
    protected Geometry geometry;

    /** Constructors and copy **/
    public ChemicalSink(){
        super("chemical_sink");
    }
    public ChemicalSink(double[] position, ChemicalFlux... fluxes){
        this();
        this.position_x = position[0];
        this.position_y = position[1];
        this.position_z = position[2];
        this.active = true;
        this.fluxes = new ArrayList<>();
        for(ChemicalFlux flux : fluxes)
            this.fluxes.add(flux);
    }
    public ChemicalSink(double[] position, ArrayList<ChemicalFlux> fluxes){
        this();
        this.position_x = position[0];
        this.position_y = position[1];
        this.position_z = position[2];
        this.fluxes = fluxes;
    }
    public ChemicalSink(double[] position, boolean active, ChemicalFlux... fluxes){
        this();
        this.position_x = position[0];
        this.position_y = position[1];
        this.position_z = position[2];
        this.active = active;
        this.fluxes = new ArrayList<>();
        for(ChemicalFlux flux : fluxes)
            this.fluxes.add(flux);
    }
    public ChemicalSink(double[] position, boolean active, ArrayList<ChemicalFlux> fluxes){
        this();
        this.position_x = position[0];
        this.position_y = position[1];
        this.position_z = position[2];
        this.active = active;
        this.fluxes = fluxes;
    }
    public ChemicalSink(double position_x, double position_y, double position_z, boolean active, ArrayList<ChemicalFlux> fluxes){
        this();
        this.position_x = position_x;
        this.position_y = position_y;
        this.position_z = position_z;
        this.active = active;
        this.fluxes = fluxes;
    }
    public ChemicalSink getCopy(){
        ChemicalSink sink = new ChemicalSink(position_x, position_y, position_z, active, new ArrayList((ArrayList<ChemicalFlux>)fluxes.clone()));
        sink.device_id = device_id;
        return sink;
    }

    /** Initialise **/
    public void init(Model model){
        geometry = new Sphere(0);
        geometry.setSoNode(World.getInstance().getSpatialOrganizationNodeInstance(new double[]{position_x, position_y, position_z}, geometry));
        geometry.setGeometric(false);
    }

    /** Run **/
    public void run(){
        if(!active)
            return;
        for(ChemicalFlux flux : fluxes)
            geometry.modifyExtracellularQuantity(flux.getSpeciesId(), -flux.getRate());
    }

    /** Getters and setters **/
    public ArrayList<ChemicalFlux> getFluxes(){
        return fluxes;
    }
    public void removeFlux(ChemicalFlux flux){
        if(fluxes != null)
            fluxes.remove(flux);
    }
    public Geometry getGeometry(){
        return geometry;
    }
    public void setGeometry(Geometry geometry){
        this.geometry = geometry;
    }
    public boolean isActive(){
        return active;
    }
    public void setActive(boolean active){
        this.active = active;
    }
}
