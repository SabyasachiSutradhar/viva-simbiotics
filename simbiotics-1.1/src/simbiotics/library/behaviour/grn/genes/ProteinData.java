package simbiotics.library.behaviour.grn.genes;

import simbiotics.plugs.interfaces.iCopiable;

/**
 Created by jonny on 27/06/16. */
public class ProteinData implements iCopiable {
    public double protein;

    public ProteinData(){}
    public ProteinData(double protein){
        this.protein = protein;
    }

    @Override
    public ProteinData getCopy(){
        return new ProteinData(protein);
    }
    public ProteinData divide(double volume_ratio){;
        double new_protein = protein * (1 - volume_ratio);
        protein *= volume_ratio;
        return new ProteinData(new_protein);
    }
}
