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

package simbiotics.library.structures;

import simbiotics.utils.json.JSONObject;

/**
 * Created by jonny on 02/02/16.
 */
public class NetworkData {
    private String network_id;
    private double network_time_step;
    private String network_states_id;
    private String network_transitions_id;

    public String getNetworkId() {
        return network_id;
    }
    public void setNetworkId(String network_id) {
        this.network_id = network_id;
    }
    public double getNetworkTimeStep() {
        return network_time_step;
    }
    public void setNetworkTimeStep(double network_time_step) {
        this.network_time_step = network_time_step;
    }
    public String getNetworkStatesId() {
        return network_states_id;
    }
    public void setNetworkStatesId(String network_states_id) {
        this.network_states_id = network_states_id;
    }
    public String getNetworkTransitionsId() {
        return network_transitions_id;
    }
    public void setNetworkTransitionsId(String network_transitions_id) {
        this.network_transitions_id = network_transitions_id;
    }

    public void parseJSONParameters(JSONObject network_data) {
        network_id = network_data.getString("network_id");
        network_time_step = network_data.getDouble("time_step");
        network_states_id = network_data.getString("states_id");
        network_transitions_id =  network_data.has("transitions_id") ? network_data.getString("transitions_id") : null;
    }
}