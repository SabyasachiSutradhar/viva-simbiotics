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

import simbiotics.utils.annotations.DomainBinding;
import simbiotics.core.engine.Constants;
import simbiotics.core.model.World;
import cx3dp.physics.Volumen;

import java.awt.Color;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;

import cx3dp.utilities.serialisation.CustomSerializable;

/**
 * Represents a diffusible or non-diffusible chemical, whether it is extra-cellular, membrane-bounded
 * or intra-cellular.
 *
 * @author Jonathan Naylor, fredericzubler
 */


public class Chemical implements Serializable, CustomSerializable {

    @DomainBinding(target="chemicals")
    public String chemical_id = "";
    public double diffusion_constant = 1.0;
    public double degradation_constant = 0.1;
    public boolean diffusable = false;
    protected Color color;
    protected double future_quantity;
    protected double quantity;

    /** Constructors and copy **/
    public Chemical(){
        this.diffusable = false;
    }
    public Chemical(boolean diffusable){
        this.diffusable = diffusable;
        if(!diffusable){
            diffusion_constant = 0.0;
            degradation_constant = 0.0;
        }
    }
    public Chemical(String chemical_id){
        this(chemical_id, 0, 0, false, Color.CYAN);
    }
    public Chemical(String chemical_id, double diffusion_constant, double degradation_constant){
        this(chemical_id, diffusion_constant, degradation_constant, true, Color.CYAN);
    }
    public Chemical(String chemical_id, double diffusion_constant, double degradation_constant, boolean diffusable){
        this(chemical_id, diffusion_constant, degradation_constant, diffusable, Color.CYAN);
    }
    public Chemical(String chemical_id, double diffusion_constant, double degradation_constant, Color colour){
        this(chemical_id, diffusion_constant, degradation_constant, true, colour);
    }
    public Chemical(String chemical_id, double diffusion_constant, double degradation_constant, boolean diffusable, Color colour){
        this.chemical_id = chemical_id;
        this.color = colour;
        this.diffusion_constant = diffusion_constant;
        this.degradation_constant = degradation_constant;
        this.diffusable = diffusable;
        if(!World.getInstance().getChemicalMap().containsKey(chemical_id))
            World.getInstance().installChemicalSpecies(this);
    }
    public Chemical getCopy(){
        return new Chemical(chemical_id, diffusion_constant, degradation_constant, diffusable, color);
    }

    /** Apply the calculations to the concentration quantity (evaluate quanitity to future quantity) **/
    public void applyCalculations(){
        future_quantity = future_quantity < 0 ? 0 : future_quantity;
        quantity = future_quantity;
    }

    /** Change the quantity of this substance**/
    public void changeQuantity(double amount){
        addQuantity(amount);
    }

    /** Add quantity **/
    public void addQuantity(double amount){
        synchronized(this){
            future_quantity += amount;
        }
    }

    /** Degrade the substance **/
    public void degrade(Volumen volume){
        synchronized(this){
            double decay = degradation_constant * quantity * Constants.get("TIME_STEP");
            future_quantity -= decay;
        }
    }

    /** Returns the substance Color modulated by the substance concentration (modifies alpha) **/
    public Color getConcentrationDependentColor(Volumen volume){
        int alpha = (int)(255 * getConcentration(volume) * 1.0);
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha < 0 ? 0 : alpha > 255 ? 255 : alpha);
    }

    /** Getters and setters **/
    public String getChemicalId(){
        return chemical_id;
    }
    public void setChemical_id(String chemical_id){
        this.chemical_id = chemical_id;
    }
    public double getDiffusionConstant(){
        return diffusion_constant;
    }
    public void setDiffusionConstant(double diffusionConstant){
        this.diffusion_constant = diffusionConstant;
    }
    public double getDegradationConstant(){
        return degradation_constant;
    }
    public void setDegradationConstant(double degradationConstant){
        this.degradation_constant = degradationConstant;
    }
    public Color getColor(){
        return color;
    }
    public void setColor(Color color){
        this.color = color;
    }
    public double getConcentration(Volumen volume){
        if(volume.getVolume() == 0)
            return 0;
        return quantity / volume.getVolume();
    }
    public void setConcentration(double concentration, Volumen volume){
        future_quantity = volume.getVolume() * concentration;
    }
    public void setConcentration(double concentration, double volume){
        future_quantity = volume * concentration;
    }
    public double getQuantity(){
        return quantity;
    }
    public double getFutureQuantity(){
        return future_quantity;
    }
    public void setQuantity(double quantity){
        this.future_quantity = quantity;
    }

    /** Checks if 'this' Chemical is the same as substance 'o' **/
    public boolean equals(Object o){
        if(!(o instanceof Chemical))
            return false;
        Chemical s = (Chemical)o;
        return s.chemical_id.equals(chemical_id)
            && s.color.equals(color)
            && Math.abs(s.degradation_constant - degradation_constant) < 1E-10
            && Math.abs(s.diffusion_constant - diffusion_constant) < 1E-10;
    }

    public void setDiffusable(boolean diffusable){
        this.diffusable = diffusable;
    }
    public boolean isDiffusable(){
        return diffusable;
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException {
        chemical_id = is.readUTF();
        diffusion_constant = is.readDouble();
        degradation_constant = is.readDouble();
        diffusable = is.readBoolean();
        int red = is.readInt();
        int green = is.readInt();
        int blue = is.readInt();
        int alpha = is.readInt();
        color = new Color(red, green, blue, alpha);
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        os.writeUTF(chemical_id);
        os.writeDouble(diffusion_constant);
        os.writeDouble(degradation_constant);
        os.writeBoolean(diffusable);
        os.writeInt(color.getRed());
        os.writeInt(color.getGreen());
        os.writeInt(color.getBlue());
        os.writeInt(color.getAlpha());
    }

    public void loadJSONData(Object json_data){
        ArrayList data_list = (ArrayList)json_data;
        for(Object data : data_list){
            HashMap data_entry = (HashMap)data;
            String data_id = (String) data_entry.get("id");
            Object data_obj = data_entry.get("data");

            if(data_id.equals("diffusion_rate"))
                setDiffusionConstant(Double.valueOf(String.valueOf(data_obj)));

            if(data_id.equals("degradation_rate"))
                setDegradationConstant(Double.valueOf(String.valueOf(data_obj)));

            if(data_id.equals("intracellular_only"))
                setDiffusable(!Boolean.valueOf(String.valueOf(data_obj)));
        }

        System.out.println("Successfuly load chemical [id="+ getChemicalId()+", dif="+getDiffusionConstant()+", deg="+getDegradationConstant()+", diffusable="+isDiffusable()+"]");
    }
}
