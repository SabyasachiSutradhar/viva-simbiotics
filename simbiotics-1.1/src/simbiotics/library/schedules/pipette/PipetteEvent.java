package simbiotics.library.schedules.pipette;

import simbiotics.core.model.Model;
import simbiotics.plugs.interfaces.iSchedule;
import simbiotics.core.model.World;
import simbiotics.library.schedules.Schedule;

import java.io.DataInputStream;
import java.io.DataOutputStream;

/**
 * Created by jonny on 26/06/17.
 */
public class PipetteEvent  extends Schedule {

    public String chemical_id = "";
    public double position_x = 0;
    public double position_y = 0;
    public double position_z = 0;
    public double time = 0;
    public double value = 0;
    public boolean is_concentration = true;
    protected boolean executed = false;
    private double[] position;

    public PipetteEvent(){
        super("pipette_event", false);
    }
    public PipetteEvent(String chemical_id, double[] position, double time, double value){
        this();
        this.chemical_id = chemical_id;
        this.position_x = position[0];
        this.position_y = position[1];
        this.position_z = position[2];
        this.time = time;
        this.value = value;
        this.is_concentration = false;
    }
    public PipetteEvent(String chemical_id, double[] position, double time, double value, boolean is_concentration){
        this();
        this.chemical_id = chemical_id;
        this.position_x = position[0];
        this.position_y = position[1];
        this.position_z = position[2];
        this.time = time;
        this.value = value;
        this.is_concentration = is_concentration;
    }
    public PipetteEvent(String chemical_id, double position_x, double position_y, double position_z, double time, double value, boolean is_concentration){
        this();
        this.chemical_id = chemical_id;
        this.position_x = position_x;
        this.position_y = position_y;
        this.position_z = position_z;
        this.time = time;
        this.value = value;
        this.is_concentration = is_concentration;
    }
    @Override
    public iSchedule getCopy(){
        return new PipetteEvent(chemical_id, position_x, position_y, position_z, time, value, is_concentration);
    }

    public void setInputAsConcentration(boolean concentration){
        this.is_concentration = concentration;
    }

    @Override
    public void init(Model model){
        position = new double[]{position_x, position_y, position_z};
    }

    @Override
    public void run(){
        if(World.getInstance().getWorldTime() >= time){
            if(executed)
                return;
            executed = true;
            if(is_concentration)
                World.getInstance().setExtracellularConcentration(chemical_id, value + World.getInstance().getExtracellularConcentration(chemical_id, position), position);
            else
                World.getInstance().setExtracellularQuantity(chemical_id, value + World.getInstance().getExtracellularConcentration(chemical_id, position), position);
        }
    }


    @Override
    public void deserialize(DataInputStream is){

    }

    @Override
    public void serialize(DataOutputStream os){

    }
}
