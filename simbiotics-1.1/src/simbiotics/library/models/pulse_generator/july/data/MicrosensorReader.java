package simbiotics.library.models.pulse_generator.july.data;

import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.interfaces.iEncoder;
import simbiotics.plugs.interfaces.iExporter;
import simbiotics.core.model.World;
import simbiotics.library.devices.chemicals.Microsensor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 24/07/17.
 */
public class MicrosensorReader implements iEncoder {

    public ArrayList<String> chemicals;
    public String device_id;
    private HashMap<String, double[][]> chemical_map;
    private int concentration_array_size;
    private Axis axis;

    public void addChemical(String chemical){
        if(chemicals == null)
            chemicals = new ArrayList<>();
        chemicals.add(chemical);
    }

    public void setDeviceId(String device_id){
        this.device_id = device_id;
    }

    @Override
    public void encode(iExporter exporter){
        writeHeaders(exporter);
        collectData();
        writeData(exporter);
    }

    public void writeHeaders(iExporter exporter){
        for(String chemical : chemicals)
            exporter.print(chemical);
        exporter.println();
    }

    public void collectData(){
        chemical_map = new HashMap<>();
        for(String chemical : chemicals){

            double[][] concentration = World.getInstance().<Microsensor>getDeviceCasted(device_id).automate(chemical);

            chemical_map.put(chemical, concentration);
            concentration_array_size = concentration[0].length;

        }
    }

    public void writeData(iExporter exporter){
        for(int i = 0; i < concentration_array_size; i++){
            for(Map.Entry<String, double[][]> chemical_data : chemical_map.entrySet()){
                double[][] concentration = chemical_data.getValue();
                exporter.print(String.valueOf(concentration[0][i]));
            }
            exporter.println();
        }
    }

    public void setAxis(Axis axis){
        this.axis = axis;
    }
}
