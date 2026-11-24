class ParameterSweepObject(object):
	_sweep_id = ""
	_sweep_type = ""
	_target = ""
	_range = ""
	_interval = None
	_path = ""
		
	def __init__(self, _sweep_id, _sweep_type, _target, _range, _interval, _path):
		self._sweep_id = _sweep_id
		self._sweep_type = _sweep_type
		self._target = _target
		self._range = _range
		self._interval = _interval
		self._path = _path
		
	
		
	
		
