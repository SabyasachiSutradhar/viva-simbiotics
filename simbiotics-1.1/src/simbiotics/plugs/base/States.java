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

/**
 * Created by jonny on 31/10/15.
 */

import simbiotics.plugs.interfaces.iState;
import simbiotics.utils.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;


/**
 * Created by jonny on 31/10/15.
 */
public class States {
    private String states_id;
    private HashMap<String, iState> state_map;

    /** Constructors **/
    public States(){
        super();
        this.state_map = new HashMap<>();
    }
    public States(String states_id){
        super();
        setStatesId(states_id);
        this.state_map = new HashMap<>();
    }
    public States(iState... states){
        super();
        this.state_map = new HashMap<>();
        for(iState state: states)
            this.state_map.put(state.getStateId(), state);
    }
    public States(ArrayList<State> states){
        super();
        this.state_map = new HashMap<>();
        for(iState state: states)
            this.state_map.put(state.getStateId(), state);
    }
    public States getCopy() {
        States new_states = new States();
        new_states.setStatesId(states_id);

        for(iState state : getStates())
            new_states.add(state.getCopy());

        return new_states;
    }

    public void update(){
        for(iState state : state_map.values())
            state.update();
    }

    /** Get a division of this repressilator **/
    public States divide(double volume_ratio){
        States new_states = new States();
        new_states.setStatesId(states_id);

        for(iState state : getStates())
            new_states.add(state.divide(volume_ratio));

        return new_states;
    }

    /** Add, remove and get states **/
    public void add(String state_id){
        add(state_id, true);
    }
    public void add(String state_id, boolean active) {
        state_map.put(state_id, new State(state_id, active));
    }
    public void add(iState state){
        state_map.put(state.getStateId(), state);
    }
    public void add(String state_id, iState state) {
        state_map.put(state.getStateId(), state);
    }
    public void add(ArrayList<iState> states){
        for(iState state : states)
            add(state);
    }
    public void addIfNotThere(ArrayList<iState> states){
        for(iState state : states){
            if(!state_map.containsKey(state.getStateId()))
                add(state);
        }
    }
    public void removeState(String state_id) {
        state_map.remove(state_id);
    }
    public iState getState(String state_id){
        return state_map.get(state_id);
    }
    public ArrayList<iState> getStatesAsArrayList(){
        return new ArrayList<>(state_map.values());
    }
    public Collection<iState> getStates(){
        return state_map.values();
    }
    public ArrayList<iState> getStates(String type){
        ArrayList<iState> subset = new ArrayList<>();
        for(iState state : state_map.values())
            if(state.getStateType().equals(type))
                subset.add(state);
        return subset;
    }
    public ArrayList<iState> getStates(String[] state_types){
        ArrayList<iState> subset = new ArrayList<>();
        for(iState state : state_map.values()){
            for(String state_type : state_types)
                if(state.getStateId().equals(state_type))
                    subset.add(state);
        }
        return subset;
    }
    public boolean hasState(String state_id){
        return state_map.containsKey(state_id);
    }


    public String getStatesId(){
        return states_id;
    }

    public void setStatesId(String states_id){
        this.states_id = states_id;
    }

    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject state_data){

    }

    public String toString(){
        String str = "";
        for(iState state : state_map.values())
            str += (state.getStateId() + "[" + state.isActive() + "], ");
        str = str.substring(0, str.length()-2);
        return str;
    }

    public void loadAllAs(ArrayList<String> chemical_species, String type){
        for(String chemical_id : chemical_species)
            add(new Species(chemical_id, type, 0));
    }

    public void loadAllAsChemicals(ArrayList<String> chemical_species){
        for(String chemical_id : chemical_species)
            add(new Species(chemical_id, "chemical", 0));
    }
}