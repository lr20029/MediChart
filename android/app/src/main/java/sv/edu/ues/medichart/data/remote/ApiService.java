package sv.edu.ues.medichart.data.remote;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;
import sv.edu.ues.medichart.data.remote.dto.AgendaDto;
import sv.edu.ues.medichart.data.remote.dto.AppointmentCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.AppointmentDto;
import sv.edu.ues.medichart.data.remote.dto.AppointmentRescheduleRequest;
import sv.edu.ues.medichart.data.remote.dto.AppointmentStatsDto;
import sv.edu.ues.medichart.data.remote.dto.AppointmentStatusRequest;
import sv.edu.ues.medichart.data.remote.dto.AuthResponse;
import sv.edu.ues.medichart.data.remote.dto.LabAuthorizeRequest;
import sv.edu.ues.medichart.data.remote.dto.LabOrderCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.LabOrderDto;
import sv.edu.ues.medichart.data.remote.dto.LabResultRequest;
import sv.edu.ues.medichart.data.remote.dto.LabResultsRequest;
import sv.edu.ues.medichart.data.remote.dto.LabStatsDto;
import sv.edu.ues.medichart.data.remote.dto.LoginRequest;
import sv.edu.ues.medichart.data.remote.dto.MedicalRecordCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.MedicalRecordDto;
import sv.edu.ues.medichart.data.remote.dto.NextAppointmentDto;
import sv.edu.ues.medichart.data.remote.dto.ProfileUpdateRequest;
import sv.edu.ues.medichart.data.remote.dto.RefreshRequest;
import sv.edu.ues.medichart.data.remote.dto.RegisterRequest;
import sv.edu.ues.medichart.data.remote.dto.ScheduleCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.ScheduleDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.data.remote.dto.UserSummaryDto;

/** Contrato HTTP del backend MediChart (rutas relativas a API_BASE_URL). */
public interface ApiService {

    @POST("auth/login")
    Call<AuthResponse> login(@Body LoginRequest request);

    @POST("auth/refresh")
    Call<AuthResponse> refresh(@Body RefreshRequest request);

    @POST("auth/logout")
    Call<Void> logout(@Header("Authorization") String authorization);

    @POST("auth/logout")
    Call<Void> logout(@Header("Authorization") String authorization,
                      @Body RefreshRequest request);

    @POST("users/register")
    Call<AuthResponse> register(@Body RegisterRequest request);

    @GET("users/all")
    Call<List<UserSummaryDto>> allUsers();

    @GET("users/me")
    Call<UserDto> me();

    @PUT("users/me")
    Call<UserDto> updateProfile(@Body ProfileUpdateRequest request);

    @GET("appointments/agenda")
    Call<List<AgendaDto>> agenda(@Query("staffId") long staffId,
                                 @Query("from") long from,
                                 @Query("to") long to);

    @GET("appointments/next")
    Call<NextAppointmentDto> nextAppointment(@Query("patientId") long patientId,
                                             @Query("from") long from);

    @GET("appointments/counts")
    Call<AppointmentStatsDto> appointmentCounts(@Query("staffId") Long staffId,
                                                @Query("from") long from,
                                                @Query("to") long to,
                                                @Query("patientId") Long patientId);

    @GET("lab-orders/stats")
    Call<LabStatsDto> labStats(@Query("doctorId") Long doctorId,
                               @Query("since") long since);

    @GET("lab-orders/recent")
    Call<List<LabOrderDto>> recentOrders(@Query("limit") int limit,
                                         @Query("patientId") Long patientId,
                                         @Query("doctorId") Long doctorId);

    @GET("doctors")
    Call<List<UserSummaryDto>> doctors(@Query("query") String query);

    @GET("patients")
    Call<List<UserSummaryDto>> patients(@Query("query") String query);

    @GET("labs")
    Call<List<UserSummaryDto>> labs();

    @GET("appointments")
    Call<List<AppointmentDto>> appointments(@Query("patientId") Long patientId,
                                            @Query("staffId") Long staffId,
                                            @Query("from") long from,
                                            @Query("to") long to);

    @POST("appointments")
    Call<AppointmentDto> createAppointment(@Body AppointmentCreateRequest request);

    /** Crea una cita con clave de idempotencia para reintentos seguros. */
    @POST("appointments")
    Call<AppointmentDto> createAppointment(
            @Body AppointmentCreateRequest request,
            @Header("X-Idempotency-Key") String clientOpId);

    @PUT("appointments/{id}/reschedule")
    Call<AppointmentDto> rescheduleAppointment(@Path("id") long id,
                                               @Body AppointmentRescheduleRequest request);

    @PUT("appointments/{id}/status")
    Call<AppointmentDto> updateAppointmentStatus(@Path("id") long id,
                                                 @Body AppointmentStatusRequest request);

    @POST("appointments/{id}/cancel")
    Call<AppointmentDto> cancelAppointment(@Path("id") long id);

    @GET("schedules")
    Call<List<ScheduleDto>> schedules(@Query("doctorId") Long doctorId);

    @POST("schedules")
    Call<ScheduleDto> createSchedule(@Body ScheduleCreateRequest request);

    /** Crea un horario con clave de idempotencia para reintentos seguros. */
    @POST("schedules")
    Call<ScheduleDto> createSchedule(@Body ScheduleCreateRequest request,
                                     @Header("X-Idempotency-Key") String clientOpId);

    @DELETE("schedules/{id}")
    Call<Void> deleteSchedule(@Path("id") long id);

    @DELETE("schedules/{id}")
    Call<Void> deleteSchedule(@Path("id") long id, @Header("If-Match") Long expectedVersion);

    @GET("medical-records")
    Call<List<MedicalRecordDto>> medicalRecords(@Query("patientId") long patientId,
                                                @Query("type") String type);

    @POST("medical-records")
    Call<MedicalRecordDto> createMedicalRecord(@Body MedicalRecordCreateRequest request);

    /** Crea un registro médico con clave de idempotencia para reintentos seguros. */
    @POST("medical-records")
    Call<MedicalRecordDto> createMedicalRecord(
            @Body MedicalRecordCreateRequest request,
            @Header("X-Idempotency-Key") String clientOpId);

    @DELETE("medical-records/{id}")
    Call<Void> deleteMedicalRecord(@Path("id") long id);

    @POST("lab-orders")
    Call<LabOrderDto> createLabOrder(@Body LabOrderCreateRequest request);

    @POST("lab-orders")
    Call<LabOrderDto> createLabOrder(@Body LabOrderCreateRequest request,
                                     @Header("X-Idempotency-Key") String clientOpId);

    @PUT("lab-orders/{id}/authorize")
    Call<LabOrderDto> authorizeLab(@Path("id") long id, @Body LabAuthorizeRequest request);

    @PUT("lab-orders/{id}/authorize")
    Call<LabOrderDto> authorizeLab(@Path("id") long id, @Body LabAuthorizeRequest request,
                                   @Header("If-Match") Long expectedVersion);

    @PUT("lab-orders/{id}/result")
    Call<LabOrderDto> saveResult(@Path("id") long id, @Body LabResultRequest request);

    @PUT("lab-orders/{id}/result")
    Call<LabOrderDto> saveResult(@Path("id") long id, @Body LabResultRequest request,
                                 @Header("If-Match") Long expectedVersion);

    @PUT("lab-orders/{id}/results")
    Call<LabOrderDto> saveLabResults(@Path("id") long id, @Body LabResultsRequest request);

    @PUT("lab-orders/{id}/results")
    Call<LabOrderDto> saveLabResults(@Path("id") long id, @Body LabResultsRequest request,
                                     @Header("If-Match") Long expectedVersion);
}
