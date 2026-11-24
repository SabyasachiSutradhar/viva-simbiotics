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

package simbiotics.plugs.base;

import simbiotics.plugs.interfaces.iState;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 29/10/15.
 */
public class Species implements iState<Double> {

    // state id
    public String state_id = "";
    public String state_type = "";

    // state activity (active/on [true] or inhibited/off [false])
    public boolean active = true;

    // state value
    public double value = 0;
    private double future_data;
    public void addData(Double data){
        this.future_data += data;
    }

    public void update(){
        value = future_data;
    }

    /** Constructors **/
    public Species(){
        this.state_type = "quantitative_species";
    }
    public Species(String state_id){
        this();
        this.state_id = state_id;
    }

    public Species(String state_id, double value){
        this();
        this.state_id = state_id;
        this.value = value;
        this.future_data = value;
    }
    public Species(String state_id, String state_type){
        this();
        this.state_id = state_id;
        this.state_type = state_type;
    }
    public Species(String state_id, boolean active){
        this(state_id);
        this.active = active;
    }
    public Species(String state_id, String state_type, boolean active){
        this(state_id, state_type);
        this.active = active;
    }
    public Species(String state_id, String state_type, double value){
        this(state_id, state_type);
        this.value = value;
        this.future_data = value;
    }
    public Species(String state_id, String state_type, boolean active, double value){
        this(state_id, state_type, active);
        this.value = value;
        this.future_data = value;
    }
    public Species(String state_id, String state_type, boolean active, double value, double future_data){
        this(state_id, state_type, active);
        this.value = value;
        this.future_data = future_data;
    }

    /** Get a copy of the state **/
    public Species getCopy(){
        return new Species(state_id, state_type, active, value);
    }

    //////////??*************** FIX THIS!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
    /************************************************************************************/
    public Species divide(double volume_ratio){
        //value /= 2;
        //future_data /= 2;
        return new Species(state_id, state_type, active, value, future_data);
    }

    /** Getters and setters **/
    public void setStateId(String state_id){
        this.state_id = this.state_id;
    }
    public String getStateId(){
        return state_id;
    }
    public String getStateType(){
        return state_type;
    }
    public void setType(String type){
        this.state_type = type;
    }
    public boolean isActive(){
        return active;
    }
    public void setActive(boolean active){
        this.active = active;
    }
    public Double getValue(){
        return value;
    }
    public void setValue(Double value){
        this.future_data = value;
    }
    public String toString(){
        return state_id + "[" + active + "]";
    }
    public boolean hasData(){ return true; }
    public void setStateType(String state_type){
        this.state_type = state_type;
    }
    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void serialize(DataOutputStream os) throws IOException{

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }
}
