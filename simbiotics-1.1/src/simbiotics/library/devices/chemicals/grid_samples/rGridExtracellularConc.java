package simbiotics.library.devices.chemicals.grid_samples;

import simbiotics.core.model.World;

/**
 * Created by jonny on 02/09/17.
 */
public class rGridExtracellularConc extends rGridChemicalSampler {


    public rGridExtracellularConc(){
        this(null, false);
    }
    public rGridExtracellularConc(String chemical_id){
        this(chemical_id, false);
    }
    public rGridExtracellularConc(String chemical_id, boolean interpolated){
        super(chemical_id, interpolated);
    }

    public double execute(String chemical_id, double[] position){
        return interpolated ? World.getInstance().getExtracellularSheppardConcentration(chemical_id, position) : World.getInstance().getExtracellularConcentration(chemical_id, position);
    }


    public String getName(){
        return "extracellular_concentration";
    }
}
