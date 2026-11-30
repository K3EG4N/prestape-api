package com.prestape.service;

import com.prestape.constants.PersonConstants;
import com.prestape.dto.request.me.UpdateProfileRequest;
import com.prestape.dto.request.person.create.CreatePersonRequest;
import com.prestape.dto.request.person.update.UpdatePersonRequest;
import com.prestape.entity.Person;
import com.prestape.entity.User;
import com.prestape.exception.custom.ConflictException;
import com.prestape.repository.PersonRepository;
import com.prestape.util.RandomCodeGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.prestape.util.TextUtils;

import java.util.Optional;

/**
 * Perfiles personales asociados a las cuentas. El DNI es único entre perfiles activos.
 */
@Service
public class PersonService {

    private final PersonRepository personRepository;

    public PersonService(PersonRepository personRepository) {
        this.personRepository = personRepository;
    }

    /**
     * Crea el perfil de una cuenta y la marca como completa.
     *
     * @param user cuenta sin perfil
     * @param request datos personales
     */
    @Transactional
    public void createForUser(User user, CreatePersonRequest request) {
        if (user.isProfileCompleted()) {
            throw new ConflictException("El usuario ya tiene un perfil registrado");
        }

        if (personRepository.existsByDocumentNumberAndDeletedAtIsNull(request.documentNumber())) {
            throw new ConflictException("El DNI ya está registrado");
        }

        Person person = new Person(
                user,
                RandomCodeGenerator.generateUnique(
                        PersonConstants.CODE_PREFIX, PersonConstants.CODE_LENGTH, personRepository::existsByCode),
                request.documentNumber(),
                request.firstName().trim(),
                TextUtils.trimToNull(request.middleName()),
                request.paternalSurname().trim(),
                TextUtils.trimToNull(request.maternalSurname()),
                request.phone());

        Person saved = personRepository.save(person);
        user.markProfileCompleted();
    }

    /**
     * Busca el perfil activo de una cuenta.
     *
     * @param userId cuenta
     * @return perfil, si existe
     */
    @Transactional(readOnly = true)
    public Optional<Person> findActiveByUserId(Long userId) {
        return personRepository.findByUserIdAndDeletedAtIsNull(userId);
    }

    /**
     * Actualiza un perfil validando que el DNI siga siendo único.
     *
     * @param person perfil existente
     * @param request nuevos datos
     */
    @Transactional
    public void update(Person person, UpdatePersonRequest request) {
        if (personRepository.existsByDocumentNumberAndDeletedAtIsNullAndIdNot(
                request.documentNumber(), person.getId())) {
            throw new ConflictException("El DNI ya está registrado");
        }

        person.update(
                request.documentNumber(),
                request.firstName().trim(),
                TextUtils.trimToNull(request.middleName()),
                request.paternalSurname().trim(),
                TextUtils.trimToNull(request.maternalSurname()),
                request.phone());
    }

    @Transactional
    public void updateOwn(Person person, UpdateProfileRequest request) {
        person.update(
                person.getDocumentNumber(),
                request.firstName().trim(),
                TextUtils.trimToNull(request.middleName()),
                request.paternalSurname().trim(),
                TextUtils.trimToNull(request.maternalSurname()),
                request.phone());
    }
}
