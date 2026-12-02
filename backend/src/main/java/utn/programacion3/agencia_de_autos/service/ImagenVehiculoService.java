package utn.programacion3.agencia_de_autos.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utn.programacion3.agencia_de_autos.dto.request.ImagenVehiculoRequestDTO;
import utn.programacion3.agencia_de_autos.dto.response.ImagenVehiculoResponseDTO;
import utn.programacion3.agencia_de_autos.exception.NegocioException;
import utn.programacion3.agencia_de_autos.mapper.ImagenVehiculoMapper;
import utn.programacion3.agencia_de_autos.model.ImagenVehiculo;
import utn.programacion3.agencia_de_autos.model.Vehiculo;
import utn.programacion3.agencia_de_autos.repository.ImagenVehiculoRepository;
import utn.programacion3.agencia_de_autos.repository.VehiculoRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ImagenVehiculoService {

    public static final int MAXIMO_IMAGENES_POR_VEHICULO = 10;

    private final ImagenVehiculoRepository imagenVehiculoRepository;
    private final VehiculoRepository vehiculoRepository;
    private final ImagenVehiculoMapper imagenVehiculoMapper;

    // Crear imagen
    @Transactional
    public ImagenVehiculoResponseDTO crearImagen(ImagenVehiculoRequestDTO request){

        Vehiculo vehiculo = vehiculoRepository.findById(request.getVehiculoId())
                .orElseThrow(() -> new RuntimeException("Vehiculo no encontrado"));

        if (imagenVehiculoRepository.countByVehiculoId(vehiculo.getId()) >= MAXIMO_IMAGENES_POR_VEHICULO) {
            throw new NegocioException("Un vehículo puede tener hasta "
                    + MAXIMO_IMAGENES_POR_VEHICULO + " imágenes.");
        }

        boolean esPrincipal = Boolean.TRUE.equals(request.getEsPrincipal());

        if (esPrincipal) {
            desmarcarImagenPrincipalExistente(vehiculo.getId(), null);
        }

        ImagenVehiculo imagen = imagenVehiculoMapper.toEntity(request);
        imagen.setEsPrincipal(esPrincipal);
        imagen.setVehiculo(vehiculo);

        ImagenVehiculo imagenGuardada = imagenVehiculoRepository.save(imagen);

        return imagenVehiculoMapper.toResponse(imagenGuardada);
    }

    // Obtener todas las imagenes
    @Transactional(readOnly = true)
    public List<ImagenVehiculoResponseDTO> obtenerTodas(){

        return imagenVehiculoRepository.findAll()
                .stream()
                .map(imagenVehiculoMapper::toResponse)
                .toList();
    }

    // Obtener imagen por ID
    @Transactional(readOnly = true)
    public ImagenVehiculoResponseDTO obtenerPorId(Long id){

        ImagenVehiculo imagen = imagenVehiculoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Imagen no encontrada"));

        return imagenVehiculoMapper.toResponse(imagen);
    }

    // Obtener imagenes por vehiculo
    @Transactional(readOnly = true)
    public List<ImagenVehiculoResponseDTO> obtenerPorVehiculo(Long vehiculoId){

        return imagenVehiculoRepository.findByVehiculoId(vehiculoId)
                .stream()
                .map(imagenVehiculoMapper::toResponse)
                .toList();
    }

    // Actualizar imagen
    @Transactional
    public ImagenVehiculoResponseDTO actualizarImagen(Long id, ImagenVehiculoRequestDTO request){

        ImagenVehiculo imagen = imagenVehiculoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Imagen no encontrada"));

        Vehiculo vehiculo = vehiculoRepository.findById(request.getVehiculoId())
                .orElseThrow(() -> new RuntimeException("Vehiculo no encontrado"));

        boolean esPrincipal = Boolean.TRUE.equals(request.getEsPrincipal());

        if (esPrincipal) {
            desmarcarImagenPrincipalExistente(vehiculo.getId(), id);
        }

        imagen.setUrl(request.getUrl());
        imagen.setEsPrincipal(esPrincipal);
        imagen.setVehiculo(vehiculo);

        ImagenVehiculo imagenActualizada = imagenVehiculoRepository.save(imagen);

        return imagenVehiculoMapper.toResponse(imagenActualizada);
    }

    // Eliminar imagen
    @Transactional
    public void eliminarImagen(Long id){

        ImagenVehiculo imagen = imagenVehiculoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Imagen no encontrada"));

        imagenVehiculoRepository.delete(imagen);
    }

    private void desmarcarImagenPrincipalExistente(Long vehiculoId, Long imagenIdActual) {
        imagenVehiculoRepository.findByVehiculoIdAndEsPrincipalTrue(vehiculoId)
                .ifPresent(principalActual -> {
                    if (imagenIdActual == null || !principalActual.getId().equals(imagenIdActual)) {
                        principalActual.setEsPrincipal(false);
                        imagenVehiculoRepository.save(principalActual);
                    }
                });
    }

    @Transactional(readOnly = true)
    public String obtenerUrlPrincipal(Long vehiculoId) {
        return imagenVehiculoRepository
                .findByVehiculoIdAndEsPrincipalTrue(vehiculoId)
                .map(ImagenVehiculo::getUrl)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<String> obtenerTodasLasUrls(Long vehiculoId) {
        return imagenVehiculoRepository
                .findByVehiculoId(vehiculoId)
                .stream()
                .map(ImagenVehiculo::getUrl)
                .toList();
    }
}
