package utn.programacion3.agencia_de_autos.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utn.programacion3.agencia_de_autos.dto.request.ModeloRequestDTO;
import utn.programacion3.agencia_de_autos.dto.response.ModeloResponseDTO;
import utn.programacion3.agencia_de_autos.exception.NegocioException;
import utn.programacion3.agencia_de_autos.mapper.ModeloMapper;
import utn.programacion3.agencia_de_autos.model.Marca;
import utn.programacion3.agencia_de_autos.model.Modelo;
import utn.programacion3.agencia_de_autos.repository.MarcaRepository;
import utn.programacion3.agencia_de_autos.repository.ModeloRepository;

import java.util.List;
import java.util.TreeSet;

@Service
@RequiredArgsConstructor
public class ModeloService {

    private final ModeloRepository modeloRepository;
    private final MarcaRepository marcaRepository;
    private final ModeloMapper modeloMapper;

    // Crear un nuevo modelo
    public ModeloResponseDTO crearModelo(ModeloRequestDTO request) {

        Marca marca = marcaRepository.findById(request.getMarcaId())
                .orElseThrow(() -> new RuntimeException("Marca no encontrada"));

        boolean seCreaActivo = request.getActivo() == null || request.getActivo();
        if (seCreaActivo && !Boolean.TRUE.equals(marca.getActivo())) {
            throw new NegocioException("La marca " + marca.getNombre()
                    + " está inactiva: no se pueden crear modelos activos de una marca inactiva.");
        }

        if (modeloRepository.existsByMarcaIdAndNombreIgnoreCaseAndTipoModelo(
                marca.getId(), request.getNombre().trim(), request.getTipoModelo())) {
            throw new NegocioException("Ya existe el modelo " + request.getNombre().trim()
                    + " (" + request.getTipoModelo() + ")"
                    + " para la marca " + marca.getNombre() + ".");
        }

        Modelo modelo = modeloMapper.toEntity(request);

        modelo.setMarca(marca);
        validarAniosNoFuturos(request.getAnios());
        modelo.setAnios(new TreeSet<>(request.getAnios()));
        modelo.setTipoModelo(request.getTipoModelo());
        if (request.getActivo() != null)
        { modelo.setActivo(request.getActivo()); }

        Modelo modeloGuardado = modeloRepository.save(modelo);

        return modeloMapper.toResponse(modeloGuardado);
    }

    // Un modelo no puede tener años de fabricación posteriores al actual
    private void validarAniosNoFuturos(java.util.Collection<Integer> anios) {
        int anioActual = java.time.Year.now().getValue();
        for (Integer anio : anios) {
            if (anio > anioActual)
                throw new NegocioException("El año " + anio + " es posterior al actual (" + anioActual + ")");
        }
    }

    // Obtener todos los modelos
    @Transactional(readOnly = true)
    public List<ModeloResponseDTO> listarModelos() {

        return modeloRepository.findAll()
                .stream()
                .map(modeloMapper::toResponse)
                .toList();
    }

    // Obtener modelo por ID
    @Transactional(readOnly = true)
    public ModeloResponseDTO obtenerModeloPorId(Long id) {

        Modelo modelo = modeloRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Modelo no encontrado"));

        return modeloMapper.toResponse(modelo);
    }

    // Actualizar modelo
    public ModeloResponseDTO actualizarModelo(Long id, ModeloRequestDTO request) {

        Modelo modelo = modeloRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Modelo no encontrado"));

        Marca marca = marcaRepository.findById(request.getMarcaId())
                .orElseThrow(() -> new RuntimeException("Marca no encontrada"));

        if (Boolean.TRUE.equals(request.getActivo()) && !Boolean.TRUE.equals(marca.getActivo())) {
            throw new NegocioException("La marca " + marca.getNombre()
                    + " está inactiva: no se puede activar un modelo de una marca inactiva.");
        }

        if (modeloRepository.existsByMarcaIdAndNombreIgnoreCaseAndTipoModeloAndIdNot(
                marca.getId(), request.getNombre().trim(), request.getTipoModelo(), id)) {
            throw new NegocioException("Ya existe el modelo " + request.getNombre().trim()
                    + " (" + request.getTipoModelo() + ")"
                    + " para la marca " + marca.getNombre() + ".");
        }

        modelo.setNombre(request.getNombre());
        modelo.setMarca(marca);
        validarAniosNoFuturos(request.getAnios());
        modelo.setAnios(new TreeSet<>(request.getAnios()));
        modelo.setTipoModelo(request.getTipoModelo());
        if (request.getActivo() != null) {
            // Solo si el estado realmente cambia deja de depender de la marca
            if (!request.getActivo().equals(modelo.getActivo()))
                modelo.setInactivoPorMarca(false);
            modelo.setActivo(request.getActivo());
        }

        Modelo modeloActualizado = modeloRepository.save(modelo);

        return modeloMapper.toResponse(modeloActualizado);
    }

    // Eliminar modelo
    public void eliminarModelo(Long id) {

        Modelo modelo = modeloRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Modelo no encontrado"));

        modeloRepository.delete(modelo);
    }
}