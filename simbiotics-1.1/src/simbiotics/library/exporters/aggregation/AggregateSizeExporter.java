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

package simbiotics.library.exporters.aggregation;

import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.devices.measure.AggregateSize;
import simbiotics.plugs.base.JSONExporter;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONArray;
import simbiotics.utils.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class AggregateSizeExporter extends JSONExporter {

    private JSONArray json_array;

	/** Constructors and copy **/
	public AggregateSizeExporter(){
		super();
        setExporterType("aggregate_size");
	}
	public AggregateSizeExporter(double period){
		super();
		setPeriod(period);
		setExporterType("aggregate_size");
	}
	public AggregateSizeExporter(String file, double period){
		super(file);
		setPeriod(period);
        setExporterType("aggregate_size");
	}
	public AggregateSizeExporter getCopy(){
		return new AggregateSizeExporter(file_path, period);
	}

	/** Initialise the bond exporter **/
	public void init(Model model){
		super.init(model);
        json_array = new JSONArray();
        json_object.put("aggregates", json_array);
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data){
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
	}

	/** Run method **/
	public void run(){

        // create a new JSON results object
        JSONObject json_result = new JSONObject();
        JSONArray json_result_array = new JSONArray();

		// calculate aggregate data
		AggregateSize.calculateAggregateSizes();

		// print the time and average aggregate size
        json_result.put("time", World.getInstance().getWorldTime());
        json_result.put("average", AggregateSize.getAverageAggregateSize());
        json_result.put("results", json_result_array);

		// print the aggregate size data
		ArrayList<Integer> aggregates = AggregateSize.getAggregates();
		HashMap<Integer, Integer> aggregates_collated = new HashMap<>();

		// collate the raw aggregate data into the aggregate map (convert the list to map, recording the frequency of aggregate sizes in the list)
		for(int i = 0; i < aggregates.size(); i++){

            // get the aggregate key (the aggregate size)
			int aggregate_key = aggregates.get(i);

            // if there are no readings for an aggregate of this size, initialise its frequency to be 0
			if(!aggregates_collated.containsKey(aggregate_key))
                aggregates_collated.put(aggregate_key, 0);

            // get the aggregate value (current frequency for this aggregate size)
            int aggregate_value = aggregates_collated.get(aggregate_key);

            // calculate and store the new aggregate frequency
            aggregates_collated.put(aggregate_key, aggregate_value + 1);
		}

		// print out all of the aggregate map data
		for(Map.Entry<Integer, Integer> aggregate_data : aggregates_collated.entrySet()){
            JSONObject json_aggregate = new JSONObject();
            json_aggregate.put("size", aggregate_data.getKey());
            json_aggregate.put("frequency", aggregate_data.getValue());
            json_result_array.put(json_aggregate);
        }

        // add the result to the results array
        json_array.put(json_result);
	}

	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}